package ict.minesunshineone.chinesefood.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.ClassFileLocator;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.ClassReader;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.ClassVisitor;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.MethodVisitor;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Type;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.hasDescriptor;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.is;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;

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

    private final NativeHookInstaller.InstalledHook hook;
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
        Layout layout = Layout.resolve();
        Class<?> codClass = EntityClassResolver.cod();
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

        try {
            this.hook = NativeHookInstaller.retransform(
                    KEY_SPAWNS,
                    named("net.minecraft.world.level.NaturalSpawner"),
                    1,
                    (builder, type, loader, module, domain) -> layout.apply(builder, boundSlot, codClass));
        } catch (Throwable error) {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
            throw error;
        }
    }

    // Canvas supplies the spawning chunk instead of a ServerLevel to both pool callbacks.
    private static Object spawnLevel(Object source) {
        return source instanceof LevelChunk chunk ? chunk.getLevel() : source;
    }

    @SuppressWarnings("unused")
    private static Object invokePool(BooleanSupplier active, PoolFn fn, Object level, Object pos, Object original) {
        return active.getAsBoolean() ? fn.apply(spawnLevel(level), pos, original) : original;
    }

    @SuppressWarnings("unused")
    private static boolean invokeMembership(BooleanSupplier active, MembershipFn fn, Object entry, Object level, Object pos) {
        return !active.getAsBoolean() || fn.test(entry, spawnLevel(level), pos);
    }

    record Layout(String loop, Method pool, Method validate, Method membership, Method create,
                  Method chunkPool, Method chunkValidate) {
        static Layout resolve() {
            try {
                Class<NaturalSpawner> owner = NaturalSpawner.class;
                Method create = owner.getDeclaredMethod("getMobForSpawn", ServerLevel.class, EntityType.class);
                Method validate;
                Class<?> poolSource;
                try {
                    validate = owner.getDeclaredMethod("isValidSpawnPostitionForType",
                            ServerLevel.class, MobCategory.class, StructureManager.class, ChunkGenerator.class,
                            MobSpawnSettings.SpawnerData.class, BlockPos.MutableBlockPos.class, double.class);
                    poolSource = ServerLevel.class;
                } catch (NoSuchMethodException standardMissing) {
                    // Canvas passes the chunk and RNG before distance; selection arguments stay at 4/5.
                    validate = owner.getDeclaredMethod("isValidSpawnPostitionForType",
                            ServerLevel.class, MobCategory.class, StructureManager.class, ChunkGenerator.class,
                            MobSpawnSettings.SpawnerData.class, BlockPos.MutableBlockPos.class,
                            LevelChunk.class, RandomSource.class, double.class);
                    poolSource = LevelChunk.class;
                }
                Method membership = owner.getDeclaredMethod("canSpawnMobAt",
                        poolSource, StructureManager.class, ChunkGenerator.class, MobCategory.class,
                        MobSpawnSettings.SpawnerData.class, BlockPos.class);
                Method pool;
                try {
                    pool = owner.getDeclaredMethod("mobsAt", poolSource, StructureManager.class,
                            ChunkGenerator.class, MobCategory.class, BlockPos.class, Holder.class);
                } catch (NoSuchMethodException withoutBiome) {
                    pool = owner.getDeclaredMethod("mobsAt", poolSource, StructureManager.class,
                            ChunkGenerator.class, MobCategory.class, BlockPos.class);
                }
                Method chunkPool = null;
                Method chunkValidate = null;
                for (Method method : owner.getDeclaredMethods()) {
                    if (method.getName().equals("mobsAtWithChunk")) {
                        chunkPool = withChunk(method, pool, false);
                    } else if (method.getName().equals("isValidSpawnPostitionForTypeWithChunk")) {
                        chunkValidate = withChunk(method, validate, true);
                    }
                }
                if ((chunkPool == null) != (chunkValidate == null)) {
                    throw new IllegalStateException("Incomplete NaturalSpawner WithChunk hooks");
                }
                return new Layout(spawnLoop(create), pool, validate, membership, create, chunkPool, chunkValidate);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Native croaker spawn signatures changed", error);
            }
        }

        private static Method withChunk(Method method, Method original, boolean allowFirstAttempt) {
            List<Class<?>> expected = new ArrayList<>(List.of(original.getParameterTypes()));
            expected.add(LevelChunk.class);
            if (allowFirstAttempt && method.getParameterCount() == expected.size() + 1) {
                expected.add(boolean.class);
            }
            if (!expected.equals(List.of(method.getParameterTypes())) || method.getReturnType() != original.getReturnType()) {
                throw new IllegalStateException("Unexpected NaturalSpawner signature: " + method);
            }
            return method;
        }

        // Leaf retains the eight-argument overload as a delegating wrapper. Scope only the
        // method that creates mobs, never both the wrapper and the loop it calls.
        private static String spawnLoop(Method create) {
            String owner = Type.getInternalName(NaturalSpawner.class);
            String target = Type.getMethodDescriptor(create);
            List<String> loops = new ArrayList<>();
            new ClassReader(ClassFileLocator.ForClassLoader.read(NaturalSpawner.class)).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (!name.equals("spawnCategoryForPosition") || (access & Opcodes.ACC_STATIC) == 0) {
                        return null;
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String type, String method, String desc, boolean itf) {
                            if (opcode == Opcodes.INVOKESTATIC && owner.equals(type) && create.getName().equals(method)
                                    && target.equals(desc)) {
                                loops.add(descriptor);
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (loops.size() != 1) {
                throw new IllegalStateException("Unexpected NaturalSpawner spawn loops: " + loops);
            }
            return loops.getFirst();
        }

        DynamicType.Builder<?> apply(DynamicType.Builder<?> builder, int slot, Class<?> codClass) {
            var pools = is(pool);
            var validators = is(validate);
            if (chunkPool != null) {
                pools = pools.or(is(chunkPool));
                validators = validators.or(is(chunkValidate));
            }
            return builder.visit(Advice.withCustomMapping().bind(HookSlot.class, slot).to(Pool.class).on(pools))
                    .visit(Advice.withCustomMapping().bind(HookSlot.class, slot).to(Scope.class)
                            .on(named("spawnCategoryForPosition").and(hasDescriptor(loop))))
                    .visit(Advice.withCustomMapping().bind(HookSlot.class, slot).to(Select.class).on(validators))
                    .visit(Advice.withCustomMapping().bind(HookSlot.class, slot).to(Membership.class).on(is(membership)))
                    .visit(Advice.withCustomMapping().bind(HookSlot.class, slot).bind(TargetClass.class, codClass)
                            .to(Create.class).on(is(create)));
        }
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
        this.hook.close();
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
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Argument(0) Object level,
                                @Advice.Argument(1) MobCategory category,
                                @Advice.Argument(4) Object entry,
                                @Advice.Argument(5) Object pos,
                                @Advice.Origin("#m") String method,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result,
                                @HookSlot int slot) throws Throwable {
            if (category != MobCategory.WATER_AMBIENT || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[2] instanceof Consumer select) {
                // Leaf inlines WeightedList.contains (value equality), and can skip it on the
                // first attempt. Only narrow native SUCCESS; never undo a denial or event.
                boolean accepted = result instanceof Enum<?> status && status.name().equals("SUCCESS");
                if (accepted && method.equals("isValidSpawnPostitionForTypeWithChunk")
                        && hooks[4] instanceof MethodHandle handle && !(boolean) handle.invokeExact(entry, level, pos)) {
                    result = Enum.valueOf(((Enum) result).getDeclaringClass(), "FAIL");
                    accepted = false;
                }
                select.accept(accepted ? entry : null);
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
