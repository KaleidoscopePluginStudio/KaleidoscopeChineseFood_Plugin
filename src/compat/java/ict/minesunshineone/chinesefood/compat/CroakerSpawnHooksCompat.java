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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version NaturalSpawner hooks supporting both 1.21.1 and 26.3 via NativeHookRegistry
 * dynamic slot + activeMask + zero-alloc MethodHandles and Class pointer checks.
 */
final class CroakerSpawnHooksCompat implements AutoCloseable {
    static final String KEY_SPAWNS = "chinesefood:croaker_spawns";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface TargetClass { }

    @FunctionalInterface
    interface PoolFn {
        Object apply(Object level, Object pos, Object original);
    }

    @FunctionalInterface
    interface MembershipFn {
        boolean test(Object entry, Object level, Object pos);
    }

    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private final int slot;
    private final Object[] bundle;
    private boolean closed;

    CroakerSpawnHooksCompat(
            BooleanSupplier active,
            PoolFn poolCallback,
            Supplier<AutoCloseable> scopeCallback,
            Consumer<Object> selectCallback,
            Consumer<Object> createCallback,
            MembershipFn membershipCallback) {
        int mobsAtArity = findArity(NaturalSpawner.class, "mobsAt", ServerLevel.class, MobCategory.class, 3);
        int spawnPosArity = findArity(NaturalSpawner.class, "spawnCategoryForPosition", MobCategory.class, ServerLevel.class, 1);
        Class<?> codClass = EntityClassResolver.cod();
        try {
            NaturalSpawner.class.getDeclaredMethod("isValidSpawnPostitionForType",
                    ServerLevel.class, MobCategory.class, StructureManager.class, ChunkGenerator.class,
                    MobSpawnSettings.SpawnerData.class, BlockPos.MutableBlockPos.class, double.class);
            NaturalSpawner.class.getDeclaredMethod("getMobForSpawn", ServerLevel.class, EntityType.class);
            NaturalSpawner.class.getDeclaredMethod("canSpawnMobAt",
                    ServerLevel.class, StructureManager.class, ChunkGenerator.class, MobCategory.class,
                    MobSpawnSettings.SpawnerData.class, BlockPos.class);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native croaker spawn signatures changed", error);
        }

        MethodHandle poolHandle;
        MethodHandle membershipHandle;
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            poolHandle = lookup.findStatic(CroakerSpawnHooksCompat.class, "invokePool",
                    MethodType.methodType(Object.class, BooleanSupplier.class, PoolFn.class, Object.class, Object.class, Object.class))
                    .bindTo(active).bindTo(poolCallback);
            membershipHandle = lookup.findStatic(CroakerSpawnHooksCompat.class, "invokeMembership",
                    MethodType.methodType(boolean.class, BooleanSupplier.class, MembershipFn.class, Object.class, Object.class, Object.class))
                    .bindTo(active).bindTo(membershipCallback);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot bind CroakerSpawnHooksCompat handles", error);
        }

        this.serverLoader = NaturalSpawner.class.getClassLoader();
        this.slot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_SPAWNS);
        Supplier<AutoCloseable> boundScope = () -> active.getAsBoolean() ? scopeCallback.get() : null;
        Consumer<Object> boundSelect = entry -> {
            if (active.getAsBoolean()) {
                selectCallback.accept(entry);
            }
        };
        Consumer<Object> boundCreate = mob -> {
            if (active.getAsBoolean()) {
                createCallback.accept(mob);
            }
        };
        this.bundle = new Object[] {poolHandle, boundScope, boundSelect, boundCreate, membershipHandle};
        NativeHookInstaller.bindSlot(this.serverLoader, this.slot, this.bundle);
        int boundSlot = this.slot;

        this.agent = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean applied = new AtomicBoolean();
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
                        applied.set(true);
                    }
                })
                .type(named("net.minecraft.world.level.NaturalSpawner"))
                .transform((builder, type, loader, module, domain) -> builder
                        .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Pool.class)
                                .on(named("mobsAt").and(takesArguments(mobsAtArity))))
                        .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Scope.class)
                                .on(named("spawnCategoryForPosition").and(takesArguments(spawnPosArity))
                                        .and(takesArgument(0, MobCategory.class))))
                        .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Select.class)
                                .on(named("isValidSpawnPostitionForType").and(takesArguments(7))))
                        .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(Membership.class)
                                .on(named("canSpawnMobAt").and(takesArguments(6))))
                        .visit(Advice.withCustomMapping().bind(HookSlot.class, boundSlot).bind(TargetClass.class, codClass)
                                .to(Create.class).on(named("getMobForSpawn").and(takesArguments(2)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.get()) {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native croaker spawn hooks not installed", failure.get());
        }
    }

    @SuppressWarnings("unused")
    private static Object invokePool(BooleanSupplier active, PoolFn fn, Object level, Object pos, Object original) {
        return active.getAsBoolean() ? fn.apply(level, pos, original) : original;
    }

    @SuppressWarnings("unused")
    private static boolean invokeMembership(BooleanSupplier active, MembershipFn fn, Object entry, Object level, Object pos) {
        return !active.getAsBoolean() || fn.test(entry, level, pos);
    }

    private static int findArity(Class<?> owner, String name, Class<?> arg0, Class<?> argAt, int index) {
        int best = -1;
        for (Method method : owner.getDeclaredMethods()) {
            if (!name.equals(method.getName())) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params.length > index && params[0] == arg0 && params[index] == argAt) {
                if (params.length > best) {
                    best = params.length;
                }
            }
        }
        if (best < 0) {
            throw new IllegalStateException("Missing NaturalSpawner." + name);
        }
        return best;
    }

    synchronized void setActive(boolean active) {
        if (!this.closed) {
            NativeHookInstaller.setSlotActive(this.serverLoader, this.slot, active);
        }
    }

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Croaker spawn hook reset rejected");
        }
    }

    public static final class Pool {
        @Advice.OnMethodExit
        public static void exit(@Advice.Argument(0) Object level,
                                @Advice.Argument(3) MobCategory category,
                                @Advice.Argument(4) Object pos,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result,
                                @HookSlot int slot) throws Throwable {
            if (category != MobCategory.WATER_AMBIENT || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[0] instanceof MethodHandle handle) {
                result = handle.invokeExact(level, pos, result);
            }
        }
    }

    public static final class Scope {
        @Advice.OnMethodEnter
        @SuppressWarnings("rawtypes")
        public static AutoCloseable enter(@Advice.Argument(0) MobCategory category, @HookSlot int slot) {
            if (category != MobCategory.WATER_AMBIENT || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks && hooks[1] instanceof Supplier scope ? (AutoCloseable) scope.get() : null;
        }

        @Advice.OnMethodExit(onThrowable = Throwable.class)
        public static void exit(@Advice.Enter AutoCloseable scope) throws Exception {
            if (scope != null) {
                scope.close();
            }
        }
    }

    public static final class Select {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void enter(@Advice.Argument(1) MobCategory category,
                                 @Advice.Argument(4) Object entry,
                                 @HookSlot int slot) {
            if (category != MobCategory.WATER_AMBIENT || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[2] instanceof Consumer select) {
                select.accept(entry);
            }
        }
    }

    public static final class Create {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Return Object mob,
                                @HookSlot int slot,
                                @TargetClass Class<?> codClass) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || mob == null
                    || mob.getClass() != codClass) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[3] instanceof Consumer create) {
                create.accept(mob);
            }
        }
    }

    public static final class Membership {
        @Advice.OnMethodExit
        public static void exit(@Advice.Argument(0) Object level,
                                @Advice.Argument(3) MobCategory category,
                                @Advice.Argument(4) Object entry,
                                @Advice.Argument(5) Object pos,
                                @Advice.Return(readOnly = false) boolean result,
                                @HookSlot int slot) throws Throwable {
            if (!result || category != MobCategory.WATER_AMBIENT || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[4] instanceof MethodHandle handle) {
                result = (boolean) handle.invokeExact(entry, level, pos);
            }
        }
    }
}
