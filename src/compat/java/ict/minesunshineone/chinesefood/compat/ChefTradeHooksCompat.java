package ict.minesunshineone.chinesefood.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.isStatic;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.returns;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version Chef trade hooks using NativeHookRegistry dynamic slot + activeMask + zero-alloc MethodHandles.
 */
final class ChefTradeHooksCompat implements AutoCloseable {
    static final String KEY_TRADES = "chinesefood:chef_trades";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private final ChefCareerCompat career;
    private final int slot;
    private final Object[] bundle;
    private boolean closed;

    ChefTradeHooksCompat(
            BooleanSupplier active,
            BooleanSupplier hasCosts,
            BiFunction<Object, Object, Object> poolCallback,
            CompatBridge.ChefOfferCallback offerCallback,
            CompatBridge.ChefCostCallback costCallback,
            CompatBridge.ChefPreviewCallback previewCallback) {
        this.career = new ChefCareerCompat();
        Class<?> villagerClass = EntityClassResolver.villager();
        String villagerName = villagerClass.getName();
        boolean usesVillagerTrade = ChefTradeServiceImpl.usesVillagerTrade();
        boolean needsDeferredCareer = !hasUpdateMerchantTimer(villagerClass);
        boolean hasTwoArgAiStep = hasTwoArgCustomServerAiStep(villagerClass);

        Set<String> targets = new HashSet<>();
        targets.add(villagerName);
        targets.add("net.minecraft.world.item.trading.MerchantOffer");
        targets.add("net.minecraft.server.level.ServerPlayer");

        String abstractVillagerName = null;
        if (usesVillagerTrade) {
            Class<?> abstractVillagerClass = EntityClassResolver.abstractVillager();
            abstractVillagerName = abstractVillagerClass.getName();
            try {
                for (String method : List.of("addOffersFromItemListings", "addOffersFromItemListingsWithoutDuplicates")) {
                    abstractVillagerClass.getDeclaredMethod(
                            method,
                            Class.forName("net.minecraft.world.level.storage.loot.LootContext"),
                            Class.forName("net.minecraft.world.item.trading.MerchantOffers"),
                            Class.forName("net.minecraft.core.HolderSet"),
                            int.class,
                            abstractVillagerClass);
                }
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Native chef trade selection changed", error);
            }
            targets.add(abstractVillagerName);
            targets.add("net.minecraft.world.item.trading.VillagerTrade");
        }
        try {
            villagerClass.getDeclaredMethod("updateSpecialPrices", Class.forName("net.minecraft.world.entity.player.Player"));
            if (needsDeferredCareer) {
                villagerClass.getDeclaredMethod("rewardTradeXp", Class.forName("net.minecraft.world.item.trading.MerchantOffer"));
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native chef pricing or promotion changed", error);
        }

        MethodHandle offerHandle;
        MethodHandle previewHandle;
        MethodHandle costHandle;
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            offerHandle = lookup.findStatic(ChefTradeHooksCompat.class, "invokeOffer",
                    MethodType.methodType(Object.class, BooleanSupplier.class, CompatBridge.ChefOfferCallback.class,
                            Object.class, Object.class, Object.class))
                    .bindTo(active).bindTo(offerCallback);
            previewHandle = lookup.findStatic(ChefTradeHooksCompat.class, "invokePreview",
                    MethodType.methodType(Object.class, BooleanSupplier.class, CompatBridge.ChefPreviewCallback.class,
                            Object.class, int.class, Object.class))
                    .bindTo(active).bindTo(previewCallback);
            costHandle = lookup.findStatic(ChefTradeHooksCompat.class, "invokeCost",
                    MethodType.methodType(Boolean.class, BooleanSupplier.class, BooleanSupplier.class, CompatBridge.ChefCostCallback.class,
                            Object.class, Object.class, Object.class))
                    .bindTo(active).bindTo(hasCosts).bindTo(costCallback);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot bind ChefTradeHooksCompat handles", error);
        }

        this.serverLoader = villagerClass.getClassLoader();
        this.slot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_TRADES);
        BiFunction<Object, Object, Object> boundPool = (npc, pool) ->
                (active.getAsBoolean() || ChefRegistryCompat.ownsChef()) ? poolCallback.apply(npc, pool) : pool;
        Predicate<Object> boundCareerDefer = npc -> active.getAsBoolean() && this.career.defer(npc);
        BiConsumer<Object, Object> boundCareerTick = (npc, level) -> {
            if (this.career.hasPending()) {
                this.career.tick(npc, level);
            }
        };
        BiPredicate<Object, Object> boundRestockPrice = (npc, trader) ->
                active.getAsBoolean() && ChefRestockPriceCompat.resend(npc, trader);

        this.bundle = new Object[] {
                boundPool,
                offerHandle,
                boundCareerDefer,
                boundCareerTick,
                boundRestockPrice,
                previewHandle,
                costHandle
        };
        NativeHookInstaller.bindSlot(this.serverLoader, this.slot, this.bundle);
        int boundSlot = this.slot;

        this.agent = NativeHookInstaller.instrumentation();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        String absName = abstractVillagerName;
        this.transformer = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }

                    @Override
                    public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module,
                                                 boolean loaded, DynamicType dynamic) {
                        applied.add(type.getName());
                    }
                })
                .type(namedOneOf(targets.toArray(String[]::new)))
                .transform((builder, type, loader, module, domain) -> {
                    String name = type.getName();
                    if (absName != null && name.equals(absName)) {
                        return builder.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Pool.class)
                                .on(namedOneOf("addOffersFromItemListings", "addOffersFromItemListingsWithoutDuplicates")
                                        .and(isStatic()).and(takesArguments(5))));
                    }
                    if (name.equals(villagerName)) {
                        DynamicType.Builder<?> next = builder.visit(Advice.withCustomMapping()
                                .bind(HookSlot.class, boundSlot).to(RestockPrice.class)
                                .on(named("updateSpecialPrices").and(takesArguments(1)).and(returns(void.class))));
                        if (needsDeferredCareer) {
                            if (hasTwoArgAiStep) {
                                next = next.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(CareerTick2.class)
                                        .on(named("customServerAiStep").and(takesArguments(2)).and(takesArgument(1, boolean.class))));
                            } else {
                                next = next.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(CareerTick0.class)
                                        .on(named("customServerAiStep").and(takesArguments(0))));
                            }
                            next = ChefCareerWeaveCompat.apply(next, boundSlot);
                        }
                        return next;
                    }
                    if (name.endsWith(".VillagerTrade")) {
                        return builder.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Offer.class)
                                .on(named("getOffer").and(takesArguments(1))));
                    }
                    if (name.endsWith(".ServerPlayer")) {
                        return builder.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Preview.class)
                                .on(named("sendMerchantOffers").and(takesArguments(6))));
                    }
                    return builder.visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Cost.class)
                            .on(named("satisfiedBy").and(takesArguments(2))));
                })
                .installOn(this.agent);
        if (failure.get() != null || !applied.containsAll(targets)) {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native chef trade hooks failed", failure.get());
        }
    }

    @SuppressWarnings("unused")
    private static Object invokeOffer(BooleanSupplier active, CompatBridge.ChefOfferCallback cb,
                                      Object trade, Object offer, Object context) {
        return active.getAsBoolean() ? cb.apply(trade, offer, context) : offer;
    }

    @SuppressWarnings("unused")
    private static Object invokePreview(BooleanSupplier active, CompatBridge.ChefPreviewCallback cb,
                                        Object player, int menuId, Object offers) {
        return active.getAsBoolean() ? cb.project(player, menuId, offers) : offers;
    }

    @SuppressWarnings("unused")
    private static Boolean invokeCost(BooleanSupplier active, BooleanSupplier hasCosts, CompatBridge.ChefCostCallback cb,
                                      Object offer, Object first, Object second) {
        return (active.getAsBoolean() || hasCosts.getAsBoolean()) ? cb.test(offer, first, second) : null;
    }

    private static boolean hasUpdateMerchantTimer(Class<?> villagerClass) {
        try {
            villagerClass.getDeclaredField("updateMerchantTimer");
            return true;
        } catch (NoSuchFieldException absentOn26_3) {
            return false;
        }
    }

    private static boolean hasTwoArgCustomServerAiStep(Class<?> villagerClass) {
        for (Method method : villagerClass.getDeclaredMethods()) {
            if ("customServerAiStep".equals(method.getName()) && method.getParameterCount() == 2) {
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.career.clear();
        NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Chef trade hook reset rejected");
        }
    }

    public static final class CareerTick2 {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object villager,
                                @Advice.Argument(0) Object level,
                                @Advice.Argument(1) boolean inactive,
                                @Advice.FieldValue("villagerXp") int xp,
                                @HookSlot int slot) {
            if (inactive || xp < 10 || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[3] instanceof BiConsumer consumer) {
                consumer.accept(villager, level);
            }
        }
    }

    public static final class CareerTick0 {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object villager,
                                @Advice.FieldValue("villagerXp") int xp,
                                @HookSlot int slot) {
            if (xp < 10 || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[3] instanceof BiConsumer consumer) {
                consumer.accept(villager, null);
            }
        }
    }

    public static final class RestockPrice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object villager,
                                    @Advice.Argument(0) Object trader,
                                    @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks
                    && hooks[4] instanceof BiPredicate predicate
                    && predicate.test(villager, trader);
        }
    }

    public static final class Pool {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void enter(@Advice.Argument(value = 2, readOnly = false, typing = Assigner.Typing.DYNAMIC) Object pool,
                                 @Advice.Argument(4) Object npc,
                                 @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[0] instanceof BiFunction function) {
                pool = function.apply(npc, pool);
            }
        }
    }

    public static final class Offer {
        @Advice.OnMethodExit
        public static void exit(@Advice.This Object trade,
                                @Advice.Argument(0) Object context,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object offer,
                                @HookSlot int slot) throws Throwable {
            if (offer == null || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[1] instanceof MethodHandle handle) {
                offer = handle.invokeExact(trade, offer, context);
            }
        }
    }

    public static final class Preview {
        @Advice.OnMethodEnter
        public static void enter(@Advice.This Object actor,
                                 @Advice.Argument(0) int menuId,
                                 @Advice.Argument(value = 1, readOnly = false, typing = Assigner.Typing.DYNAMIC) Object offers,
                                 @HookSlot int slot) throws Throwable {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[5] instanceof MethodHandle handle) {
                offers = handle.invokeExact(actor, menuId, offers);
            }
        }
    }

    public static final class Cost {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        public static Boolean enter(@Advice.This Object offer,
                                    @Advice.Argument(0) Object first,
                                    @Advice.Argument(1) Object second,
                                    @HookSlot int slot) throws Throwable {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[6] instanceof MethodHandle handle) {
                return (Boolean) handle.invokeExact(offer, first, second);
            }
            return null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean ours, @Advice.Return(readOnly = false) boolean result) {
            if (ours != null) {
                result = ours;
            }
        }
    }
}
