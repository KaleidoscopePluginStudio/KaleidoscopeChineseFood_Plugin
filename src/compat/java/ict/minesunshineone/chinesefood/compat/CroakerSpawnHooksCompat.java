package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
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
 * Multi-version NaturalSpawner hooks supporting both 1.21.1 (6-arg mobsAt, 6-arg spawnCategoryForPosition)
 * and 26.3 (5-arg mobsAt, 8-arg spawnCategoryForPosition) via NativeHookRegistry.
 */
final class CroakerSpawnHooksCompat implements AutoCloseable {
    static final String KEY_POOL = "chinesefood:croaker_spawn_pool";
    static final String KEY_SCOPE = "chinesefood:croaker_spawn_scope";
    static final String KEY_SELECT = "chinesefood:croaker_spawn_select";
    static final String KEY_CREATE = "chinesefood:croaker_spawn_create";
    static final String KEY_MEMBERSHIP = "chinesefood:croaker_spawn_membership";

    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;

    private final Function<Object[], Object> boundPool;
    private final Supplier<AutoCloseable> boundScope;
    private final Consumer<Object> boundSelect;
    private final Consumer<Object> boundCreate;
    private final Predicate<Object[]> boundMembership;

    CroakerSpawnHooksCompat(
            BooleanSupplier active,
            Function<Object[], Object> poolCallback,
            Supplier<AutoCloseable> scopeCallback,
            Consumer<Object> selectCallback,
            Consumer<Object> createCallback,
            Predicate<Object[]> membershipCallback) {
        int mobsAtArity = findArity(NaturalSpawner.class, "mobsAt", ServerLevel.class, MobCategory.class, 3);
        int spawnPosArity = findArity(NaturalSpawner.class, "spawnCategoryForPosition", MobCategory.class, ServerLevel.class, 1);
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

        this.serverLoader = NaturalSpawner.class.getClassLoader();
        this.boundPool = args -> active.getAsBoolean() ? poolCallback.apply(args) : args[2];
        this.boundScope = () -> active.getAsBoolean() ? scopeCallback.get() : null;
        this.boundSelect = entry -> {
            if (active.getAsBoolean()) {
                selectCallback.accept(entry);
            }
        };
        this.boundCreate = mob -> {
            if (active.getAsBoolean()) {
                createCallback.accept(mob);
            }
        };
        this.boundMembership = args -> !active.getAsBoolean() || membershipCallback.test(args);

        NativeHookInstaller.bind(this.serverLoader, KEY_POOL, this.boundPool);
        NativeHookInstaller.bind(this.serverLoader, KEY_SCOPE, this.boundScope);
        NativeHookInstaller.bind(this.serverLoader, KEY_SELECT, this.boundSelect);
        NativeHookInstaller.bind(this.serverLoader, KEY_CREATE, this.boundCreate);
        NativeHookInstaller.bind(this.serverLoader, KEY_MEMBERSHIP, this.boundMembership);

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
                        .visit(Advice.to(Pool.class).on(named("mobsAt").and(takesArguments(mobsAtArity))))
                        .visit(Advice.to(Scope.class).on(named("spawnCategoryForPosition")
                                .and(takesArguments(spawnPosArity)).and(takesArgument(0, MobCategory.class))))
                        .visit(Advice.to(Select.class).on(named("isValidSpawnPostitionForType").and(takesArguments(7))))
                        .visit(Advice.to(Membership.class).on(named("canSpawnMobAt").and(takesArguments(6))))
                        .visit(Advice.to(Create.class).on(named("getMobForSpawn").and(takesArguments(2)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.get()) {
            unbind();
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native croaker spawn hooks not installed", failure.get());
        }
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

    private void unbind() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_POOL, this.boundPool);
        NativeHookInstaller.unbind(this.serverLoader, KEY_SCOPE, this.boundScope);
        NativeHookInstaller.unbind(this.serverLoader, KEY_SELECT, this.boundSelect);
        NativeHookInstaller.unbind(this.serverLoader, KEY_CREATE, this.boundCreate);
        NativeHookInstaller.unbind(this.serverLoader, KEY_MEMBERSHIP, this.boundMembership);
    }

    @Override
    public void close() {
        unbind();
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Croaker spawn hook reset rejected");
        }
    }

    public static final class Pool {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Argument(0) Object level, @Advice.Argument(3) MobCategory category,
                                @Advice.Argument(4) Object pos,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            if (category != MobCategory.WATER_AMBIENT) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_spawn_pool");
            if (callback instanceof Function pool) {
                result = pool.apply(new Object[] {level, pos, result});
            }
        }
    }

    public static final class Scope {
        @Advice.OnMethodEnter
        @SuppressWarnings("rawtypes")
        public static AutoCloseable enter(@Advice.Argument(0) MobCategory category) {
            if (category != MobCategory.WATER_AMBIENT) {
                return null;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_spawn_scope");
            return callback instanceof Supplier scope ? (AutoCloseable) scope.get() : null;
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
        public static void enter(@Advice.Argument(1) MobCategory category, @Advice.Argument(4) Object entry) {
            if (category != MobCategory.WATER_AMBIENT) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_spawn_select");
            if (callback instanceof Consumer select) {
                select.accept(entry);
            }
        }
    }

    public static final class Create {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Return Object mob) {
            if (mob == null || !mob.getClass().getName().endsWith(".Cod")) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_spawn_create");
            if (callback instanceof Consumer create) {
                create.accept(mob);
            }
        }
    }

    public static final class Membership {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Argument(0) Object level, @Advice.Argument(3) MobCategory category,
                                @Advice.Argument(4) Object entry, @Advice.Argument(5) Object pos,
                                @Advice.Return(readOnly = false) boolean result) {
            if (!result || category != MobCategory.WATER_AMBIENT) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_spawn_membership");
            if (callback instanceof Predicate check) {
                result = check.test(new Object[] {entry, level, pos});
            }
        }
    }
}
