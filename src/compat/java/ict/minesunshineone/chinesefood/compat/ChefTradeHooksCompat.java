package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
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
import net.momirealms.craftengine.core.util.VersionHelper;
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
 * Multi-version Chef trade hooks:
 * - MC 26.3+: hooks Villager, AbstractVillager, VillagerTrade, MerchantOffer, ServerPlayer
 * - MC 1.21.1-26.2: hooks Villager (0-arg or 2-arg customServerAiStep), MerchantOffer, ServerPlayer
 */
final class ChefTradeHooksCompat implements AutoCloseable {
    static final String KEY_POOL = "chinesefood:chef_pool";
    static final String KEY_OFFER = "chinesefood:chef_offer";
    static final String KEY_CAREER_TICK = "chinesefood:chef_career_tick";
    static final String KEY_RESTOCK_PRICE = "chinesefood:chef_restock_price";
    static final String KEY_PREVIEW = "chinesefood:chef_preview";
    static final String KEY_COST = "chinesefood:chef_cost";

    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private final ChefCareerCompat career;

    private final BiFunction<Object, Object, Object> boundPool;
    private final BiFunction<Object, Object[], Object> boundOffer;
    private final Predicate<Object> boundCareerDefer;
    private final BiConsumer<Object, Object> boundCareerTick;
    private final BiPredicate<Object, Object> boundRestockPrice;
    private final BiFunction<Object, Object[], Object> boundPreview;
    private final BiFunction<Object, Object[], Boolean> boundCost;

    ChefTradeHooksCompat(
            BooleanSupplier active,
            BooleanSupplier hasCosts,
            BiFunction<Object, Object, Object> poolCallback,
            BiFunction<Object, Object[], Object> offerCallback,
            BiFunction<Object, Object[], Boolean> costCallback,
            BiFunction<Object, Object[], Object> previewCallback) {
        this.career = new ChefCareerCompat();
        Class<?> villagerClass = EntityClassResolver.villager();
        String villagerName = villagerClass.getName();
        boolean is26_3 = VersionHelper.isOrAbove26_3;
        boolean hasTwoArgAiStep = hasTwoArgCustomServerAiStep(villagerClass);

        Set<String> targets = new HashSet<>();
        targets.add(villagerName);
        targets.add("net.minecraft.world.item.trading.MerchantOffer");
        targets.add("net.minecraft.server.level.ServerPlayer");

        String abstractVillagerName = null;
        if (is26_3) {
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
            villagerClass.getDeclaredMethod("rewardTradeXp", Class.forName("net.minecraft.world.item.trading.MerchantOffer"));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native chef pricing or promotion changed", error);
        }

        this.serverLoader = villagerClass.getClassLoader();
        this.boundPool = (npc, pool) -> (active.getAsBoolean() || ChefRegistryCompat.ownsChef())
                ? poolCallback.apply(npc, pool)
                : pool;
        this.boundOffer = (trade, args) -> active.getAsBoolean() ? offerCallback.apply(trade, args) : args[0];
        this.boundCareerDefer = npc -> active.getAsBoolean() && this.career.defer(npc);
        this.boundCareerTick = (npc, level) -> {
            if (this.career.hasPending()) {
                this.career.tick(npc, level);
            }
        };
        this.boundRestockPrice = (npc, trader) -> active.getAsBoolean() && ChefRestockPriceCompat.resend(npc, trader);
        this.boundPreview = (player, args) -> active.getAsBoolean() ? previewCallback.apply(player, args) : args[1];
        this.boundCost = (offer, args) -> (active.getAsBoolean() || hasCosts.getAsBoolean())
                ? costCallback.apply(offer, args)
                : null;

        NativeHookInstaller.bind(this.serverLoader, KEY_POOL, this.boundPool);
        NativeHookInstaller.bind(this.serverLoader, KEY_OFFER, this.boundOffer);
        NativeHookInstaller.bind(this.serverLoader, ChefCareerWeaveCompat.KEY_DEFER, this.boundCareerDefer);
        NativeHookInstaller.bind(this.serverLoader, KEY_CAREER_TICK, this.boundCareerTick);
        NativeHookInstaller.bind(this.serverLoader, KEY_RESTOCK_PRICE, this.boundRestockPrice);
        NativeHookInstaller.bind(this.serverLoader, KEY_PREVIEW, this.boundPreview);
        NativeHookInstaller.bind(this.serverLoader, KEY_COST, this.boundCost);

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
                        return builder.visit(Advice.to(Pool.class).on(
                                namedOneOf("addOffersFromItemListings", "addOffersFromItemListingsWithoutDuplicates")
                                        .and(isStatic()).and(takesArguments(5))));
                    }
                    if (name.equals(villagerName)) {
                        DynamicType.Builder<?> next = builder.visit(Advice.to(RestockPrice.class).on(
                                named("updateSpecialPrices").and(takesArguments(1)).and(returns(void.class))));
                        if (hasTwoArgAiStep) {
                            next = next.visit(Advice.to(CareerTick2.class).on(
                                    named("customServerAiStep").and(takesArguments(2)).and(takesArgument(1, boolean.class))));
                        } else {
                            next = next.visit(Advice.to(CareerTick0.class).on(
                                    named("customServerAiStep").and(takesArguments(0))));
                        }
                        return ChefCareerWeaveCompat.apply(next);
                    }
                    if (name.endsWith(".VillagerTrade")) {
                        return builder.visit(Advice.to(Offer.class).on(named("getOffer").and(takesArguments(1))));
                    }
                    if (name.endsWith(".ServerPlayer")) {
                        return builder.visit(Advice.to(Preview.class).on(named("sendMerchantOffers").and(takesArguments(6))));
                    }
                    return builder.visit(Advice.to(Cost.class).on(named("satisfiedBy").and(takesArguments(2))));
                })
                .installOn(this.agent);
        if (failure.get() != null || !applied.containsAll(targets)) {
            unbind();
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native chef trade hooks failed", failure.get());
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

    private void unbind() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_POOL, this.boundPool);
        NativeHookInstaller.unbind(this.serverLoader, KEY_OFFER, this.boundOffer);
        NativeHookInstaller.unbind(this.serverLoader, ChefCareerWeaveCompat.KEY_DEFER, this.boundCareerDefer);
        NativeHookInstaller.unbind(this.serverLoader, KEY_CAREER_TICK, this.boundCareerTick);
        NativeHookInstaller.unbind(this.serverLoader, KEY_RESTOCK_PRICE, this.boundRestockPrice);
        NativeHookInstaller.unbind(this.serverLoader, KEY_PREVIEW, this.boundPreview);
        NativeHookInstaller.unbind(this.serverLoader, KEY_COST, this.boundCost);
    }

    @Override
    public void close() {
        this.career.clear();
        unbind();
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Chef trade hook reset rejected");
        }
    }

    public static final class CareerTick2 {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object villager, @Advice.Argument(0) Object level,
                                @Advice.Argument(1) boolean inactive, @Advice.FieldValue("villagerXp") int xp) {
            if (inactive || xp < 10) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:chef_career_tick");
            if (callback instanceof BiConsumer consumer) {
                consumer.accept(villager, level);
            }
        }
    }

    public static final class CareerTick0 {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object villager, @Advice.FieldValue("villagerXp") int xp) {
            if (xp < 10) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:chef_career_tick");
            if (callback instanceof BiConsumer consumer) {
                consumer.accept(villager, null);
            }
        }
    }

    public static final class RestockPrice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object villager, @Advice.Argument(0) Object trader) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_restock_price");
            return callback instanceof BiPredicate predicate && predicate.test(villager, trader);
        }
    }

    public static final class Pool {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void enter(@Advice.Argument(value = 2, readOnly = false, typing = Assigner.Typing.DYNAMIC) Object pool,
                                 @Advice.Argument(4) Object npc) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_pool");
            if (callback instanceof BiFunction function) {
                pool = function.apply(npc, pool);
            }
        }
    }

    public static final class Offer {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object trade, @Advice.Argument(0) Object context,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object offer) {
            if (offer == null) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:chef_offer");
            if (callback instanceof BiFunction function) {
                offer = function.apply(trade, new Object[] {offer, context});
            }
        }
    }

    public static final class Preview {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void enter(@Advice.This Object actor, @Advice.Argument(0) int menuId,
                                 @Advice.Argument(value = 1, readOnly = false, typing = Assigner.Typing.DYNAMIC) Object offers) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_preview");
            if (callback instanceof BiFunction function) {
                offers = function.apply(actor, new Object[] {menuId, offers});
            }
        }
    }

    public static final class Cost {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object offer, @Advice.Argument(0) Object first, @Advice.Argument(1) Object second) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_cost");
            return callback instanceof BiFunction function ? (Boolean) function.apply(offer, new Object[] {first, second}) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean ours, @Advice.Return(readOnly = false) boolean result) {
            if (ours != null) {
                result = ours;
            }
        }
    }
}
