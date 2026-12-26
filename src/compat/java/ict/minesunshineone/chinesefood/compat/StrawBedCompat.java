package ict.minesunshineone.chinesefood.compat;

import com.mojang.datafixers.util.Either;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.ComponentUtils;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version StrawBed native adapter supporting MC 1.21.1-26.3:
 * - MC 26.3+: AbstractBedBlock + BedRule.destroyOnUse() + 5-arg ServerPlayer.startSleepInBed
 * - MC 1.21.11-26.2: EnvironmentAttributes.BED_RULE + BedRule.explodes() + 1-arg ServerPlayer.startSleepInBed(BlockPos)
 * - MC 1.21.1-1.21.10: BedBlock.canSetSpawn(Level) + 1-arg ServerPlayer.startSleepInBed(BlockPos)
 * - LivingEntity.setPosToBed: 2-arg (double, BlockPos) on 26.3+ vs 1-arg (BlockPos) on &lt;26.3
 */
final class StrawBedCompat implements CompatBridge.StrawBedService {
    static final String KEY_HOOK = "chinesefood:straw_bed";

    private static final boolean HAS_ABSTRACT_BED =
            EntityClassResolver.resolveOptional("net.minecraft.world.level.block.AbstractBedBlock") != null;
    private static final boolean HAS_BED_RULE =
            EntityClassResolver.resolveOptional("net.minecraft.world.attribute.BedRule") != null;

    private static final Statistic SLEEP_STAT = resolveSleepStat();
    private static final MethodHandle POS_HANDLE;
    private static final boolean POS_TAKES_DOUBLE;
    private static final MethodHandle MARK_SYNC;
    private static final MethodHandle LEGACY_SLEEP;
    private static final MethodHandle LEGACY_CAN_SET_SPAWN;
    private static final MethodHandle PROBLEM_MESSAGE;
    private static final ThreadLocal<Boolean> IN_POS_OVERRIDE = new ThreadLocal<>();

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(LivingEntity.class, MethodHandles.lookup());
            MethodHandle twoArg = null;
            try {
                twoArg = lookup.findVirtual(LivingEntity.class, "setPosToBed",
                        MethodType.methodType(void.class, double.class, BlockPos.class));
            } catch (NoSuchMethodException ignored) {
                // <26.3 uses 1-arg setPosToBed(BlockPos)
            }
            if (twoArg != null) {
                POS_HANDLE = twoArg;
                POS_TAKES_DOUBLE = true;
            } else {
                POS_HANDLE = lookup.findVirtual(LivingEntity.class, "setPosToBed",
                        MethodType.methodType(void.class, BlockPos.class));
                POS_TAKES_DOUBLE = false;
            }

            MethodHandles.Lookup entityLookup = MethodHandles.privateLookupIn(Entity.class, MethodHandles.lookup());
            MethodHandle syncSetter = null;
            for (String fieldName : new String[] {"needsSync", "hasImpulse"}) {
                try {
                    syncSetter = entityLookup.findSetter(Entity.class, fieldName, boolean.class)
                            .asType(MethodType.methodType(void.class, LivingEntity.class, boolean.class));
                    break;
                } catch (NoSuchFieldException ignored) {
                    // 1.21.5+ uses Entity.needsSync; 1.21.1-1.21.4 uses Entity.hasImpulse
                }
            }
            if (syncSetter == null) {
                throw new NoSuchFieldException("Entity.needsSync / Entity.hasImpulse");
            }
            MARK_SYNC = syncSetter;

            MethodHandle oneArgSleep = null;
            try {
                Method method = ServerPlayer.class.getMethod("startSleepInBed", BlockPos.class);
                oneArgSleep = MethodHandles.publicLookup().unreflect(method)
                        .asType(MethodType.methodType(Object.class, ServerPlayer.class, BlockPos.class));
            } catch (NoSuchMethodException ignored) {
                // 26.1+ uses 5-arg overload in Bed26_1
            }
            LEGACY_SLEEP = oneArgSleep;

            MethodHandle canSetSpawn = null;
            try {
                Method method = BedBlock.class.getMethod("canSetSpawn", Level.class);
                canSetSpawn = MethodHandles.publicLookup().unreflect(method)
                        .asType(MethodType.methodType(boolean.class, Level.class));
            } catch (NoSuchMethodException ignored) {
                // 26.1+ uses BedRule in Bed26_1
            }
            LEGACY_CAN_SET_SPAWN = canSetSpawn;

            Method msgMethod = null;
            for (String candidate : new String[] {"message", "getMessage"}) {
                try {
                    msgMethod = Player.BedSleepingProblem.class.getMethod(candidate);
                    break;
                } catch (NoSuchMethodException ignored) {
                    // try next MC version name
                }
            }
            if (msgMethod == null) {
                throw new NoSuchMethodException("BedSleepingProblem.message / getMessage");
            }
            PROBLEM_MESSAGE = MethodHandles.publicLookup().unreflect(msgMethod)
                    .asType(MethodType.methodType(net.minecraft.network.chat.Component.class, Player.BedSleepingProblem.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static Statistic resolveSleepStat() {
        try {
            return Statistic.valueOf("SLEEP_IN_STRAW_BED");
        } catch (IllegalArgumentException missingOn121) {
            return Statistic.SLEEP_IN_BED;
        }
    }

    @Override
    public Object rule(Object level, Object pos) {
        if (HAS_ABSTRACT_BED) {
            return Bed26_3.rule(level, pos);
        }
        if (HAS_BED_RULE) {
            return Bed1_21_11.rule(level, pos);
        }
        return level;
    }

    @Override
    public boolean destroyOnUse(Object rule) {
        if (HAS_ABSTRACT_BED) {
            return Bed26_3.destroyOnUse(rule);
        }
        if (HAS_BED_RULE) {
            return Bed1_21_11.destroyOnUse(rule);
        }
        return !legacyCanSetSpawn((Level) rule);
    }

    @Override
    public boolean canSleep(Object rule, Object level) {
        if (HAS_ABSTRACT_BED) {
            return Bed26_3.canSleep(rule, level);
        }
        if (HAS_BED_RULE) {
            return Bed1_21_11.canSleep(rule, level);
        }
        Level mcLevel = (Level) level;
        return legacyCanSetSpawn(mcLevel) && (mcLevel.isThundering() || isNight(mcLevel));
    }

    private static boolean legacyCanSetSpawn(Level level) {
        if (LEGACY_CAN_SET_SPAWN == null) {
            return true;
        }
        try {
            return (boolean) LEGACY_CAN_SET_SPAWN.invokeExact(level);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot call BedBlock.canSetSpawn", error);
        }
    }

    private static boolean isNight(Level level) {
        long dayTime = level.getWorld().getTime() % 24000L;
        return dayTime >= 12541L && dayTime <= 23458L;
    }

    @Override
    public Object sleep(Object rawPlayer, Direction facing, Object level, Object pos, Object rule) {
        if (HAS_ABSTRACT_BED) {
            return Bed26_3.sleep(rawPlayer, facing, level, pos, rule);
        }
        try {
            return LEGACY_SLEEP.invokeExact((ServerPlayer) rawPlayer, (BlockPos) pos);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot start legacy straw-bed sleep", error);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean succeeded(Object result) {
        return ((Either<Player.BedSleepingProblem, Unit>) result).right().isPresent();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Component message(Object result) {
        Player.BedSleepingProblem problem = ((Either<Player.BedSleepingProblem, Unit>) result).left().orElse(null);
        if (problem == null) {
            return null;
        }
        net.minecraft.network.chat.Component text;
        try {
            text = (net.minecraft.network.chat.Component) PROBLEM_MESSAGE.invokeExact(problem);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read BedSleepingProblem message", error);
        }
        if (text == null) {
            return null;
        }
        String json = ComponentUtils.minecraftToJson(text);
        return json == null ? null : GsonComponentSerializer.gson().deserialize(json);
    }

    @Override
    public void begin(Object raw, Object pos) {
        try {
            LivingEntity living = (LivingEntity) raw;
            org.bukkit.entity.Player actor = (org.bukkit.entity.Player) ((net.minecraft.world.entity.Entity) living).getBukkitEntity();
            if (actor.isInsideVehicle()) {
                actor.leaveVehicle();
            }
            BlockPos blockPos = (BlockPos) pos;
            invokePosToBed(living, blockPos);
            living.setPose(Pose.SLEEPING);
            living.setSleepingPos(blockPos);
            living.setDeltaMovement(Vec3.ZERO);
            MARK_SYNC.invokeExact(living, true);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot start CE straw-bed pose", error);
        }
    }

    @Override
    public void position(Object raw, Object pos) {
        try {
            invokePosToBed((LivingEntity) raw, (BlockPos) pos);
        } catch (Throwable error) {
            throw new IllegalStateException(error);
        }
    }

    private static void invokePosToBed(LivingEntity living, BlockPos pos) throws Throwable {
        IN_POS_OVERRIDE.set(Boolean.TRUE);
        try {
            if (POS_TAKES_DOUBLE) {
                POS_HANDLE.invokeExact(living, 0.25d, pos);
            } else {
                POS_HANDLE.invokeExact(living, pos);
            }
        } finally {
            IN_POS_OVERRIDE.remove();
        }
    }

    @Override
    public void wake(Object raw) {
        ((ServerPlayer) raw).stopSleepInBed(true, true);
    }

    @Override
    public void incrementSleepStat(org.bukkit.entity.Player player) {
        player.incrementStatistic(SLEEP_STAT);
    }

    @Override
    public AutoCloseable installHooks(
            BooleanSupplier enabled,
            BooleanSupplier hasOrientation,
            BooleanSupplier hasSleepers,
            BiFunction<Object, Object, Boolean> start,
            BiFunction<Object, Object, Boolean> position,
            Function<Object, Boolean> valid,
            Function<Object, Object> facing,
            Consumer<Object> tick) {
        ClassLoader serverLoader = LivingEntity.class.getClassLoader();
        BiFunction<Object, Object, Boolean> boundStart = (raw, pos) -> enabled.getAsBoolean() ? start.apply(raw, pos) : null;
        BiFunction<Object, Object, Boolean> boundPos = (raw, pos) ->
                Boolean.TRUE.equals(IN_POS_OVERRIDE.get())
                        ? null
                        : (enabled.getAsBoolean() && hasOrientation.getAsBoolean() ? position.apply(raw, pos) : null);
        Function<Object, Boolean> boundValid = raw ->
                enabled.getAsBoolean() && hasOrientation.getAsBoolean() ? valid.apply(raw) : null;
        Function<Object, Object> boundFacing = raw ->
                enabled.getAsBoolean() && hasOrientation.getAsBoolean() ? facing.apply(raw) : null;
        Consumer<Object> boundTick = raw -> {
            if (enabled.getAsBoolean() && hasSleepers.getAsBoolean()) {
                tick.accept(raw);
            }
        };

        Object[] callbacks = new Object[] { boundStart, boundPos, boundValid, boundFacing, boundTick };
        int slot = NativeHookInstaller.allocateSlot(serverLoader, KEY_HOOK);
        NativeHookInstaller.bindSlot(serverLoader, slot, callbacks);

        boolean startReturnsBoolean;
        boolean hasOneArgPos = false;
        boolean posOneArgReturnsBoolean = false;
        boolean hasTwoArgPos = false;
        boolean posTwoArgReturnsBoolean = false;
        try {
            startReturnsBoolean = LivingEntity.class.getDeclaredMethod("startSleeping", BlockPos.class).getReturnType() == boolean.class;
            try {
                posOneArgReturnsBoolean = LivingEntity.class.getDeclaredMethod("setPosToBed", BlockPos.class).getReturnType() == boolean.class;
                hasOneArgPos = true;
            } catch (NoSuchMethodException ignored) {
                // Only 2-arg overload present on future versions
            }
            try {
                posTwoArgReturnsBoolean = LivingEntity.class.getDeclaredMethod("setPosToBed", double.class, BlockPos.class).getReturnType() == boolean.class;
                hasTwoArgPos = true;
            } catch (NoSuchMethodException ignored) {
                // <26.3 only defines 1-arg setPosToBed(BlockPos)
            }
            if (!hasOneArgPos && !hasTwoArgPos) {
                throw new NoSuchMethodException("LivingEntity.setPosToBed");
            }
        } catch (ReflectiveOperationException error) {
            NativeHookInstaller.unbindSlot(serverLoader, slot, callbacks);
            throw new IllegalStateException("Native straw-bed LivingEntity signatures changed", error);
        }
        boolean weaveOneArgPos = hasOneArgPos;
        boolean weaveOneArgBoolean = posOneArgReturnsBoolean;
        boolean weaveTwoArgPos = hasTwoArgPos;
        boolean weaveTwoArgBoolean = posTwoArgReturnsBoolean;

        NativeHookInstaller.InstalledHook hook;
        try {
            hook = NativeHookInstaller.retransform(
                    "chinesefood:straw_bed",
                    namedOneOf("net.minecraft.world.entity.LivingEntity", "net.minecraft.world.entity.player.Player"),
                    2,
                    (builder, type, loader, module, domain) -> {
                        if (type.getName().endsWith(".Player")) {
                            return builder.visit(NativeHookInstaller.adviceForSlot(Tick.class, slot)
                                    .on(named("tick").and(takesArguments(0))));
                        }
                        DynamicType.Builder<?> current = builder
                                .visit(NativeHookInstaller.adviceForSlot(startReturnsBoolean ? Start.class : VoidStart.class, slot)
                                        .on(named("startSleeping").and(takesArguments(1))))
                                .visit(NativeHookInstaller.adviceForSlot(Facing.class, slot)
                                        .on(named("getBedOrientation").and(takesArguments(0))))
                                .visit(NativeHookInstaller.adviceForSlot(Exists.class, slot)
                                        .on(named("checkBedExists").and(takesArguments(0))));
                        if (weaveOneArgPos) {
                            current = current.visit(NativeHookInstaller.adviceForSlot(
                                    weaveOneArgBoolean ? PosOneArg.class : VoidPosOneArg.class, slot)
                                    .on(named("setPosToBed").and(takesArguments(1))));
                        }
                        if (weaveTwoArgPos) {
                            current = current.visit(NativeHookInstaller.adviceForSlot(
                                    weaveTwoArgBoolean ? PosTwoArg.class : VoidPosTwoArg.class, slot)
                                    .on(named("setPosToBed").and(takesArguments(2))));
                        }
                        return current;
                    });
        } catch (Throwable error) {
            NativeHookInstaller.unbindSlot(serverLoader, slot, callbacks);
            throw error;
        }
        return () -> {
            NativeHookInstaller.unbindSlot(serverLoader, slot, callbacks);
            hook.close();
        };
    }

    /** Isolated MC 1.21.11-26.2 BedRule helper. Never loaded on MC 1.21.1-1.21.10 or 26.3+. */
    private static final class Bed1_21_11 {
        private static final MethodHandle EXPLODES;

        static {
            try {
                Method method = net.minecraft.world.attribute.BedRule.class.getMethod("explodes");
                EXPLODES = MethodHandles.publicLookup().unreflect(method)
                        .asType(MethodType.methodType(boolean.class, Object.class));
            } catch (ReflectiveOperationException error) {
                throw new ExceptionInInitializerError(error);
            }
        }

        static Object rule(Object level, Object pos) {
            return ((Level) level).environmentAttributes().getValue(
                    net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE, (BlockPos) pos);
        }

        static boolean destroyOnUse(Object rule) {
            try {
                return (boolean) EXPLODES.invokeExact(rule);
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot call BedRule.explodes", error);
            }
        }

        static boolean canSleep(Object rule, Object level) {
            return ((net.minecraft.world.attribute.BedRule) rule).canSleep((Level) level);
        }
    }

    /** Isolated MC 26.3+ AbstractBedBlock / BedRule helper. Never loaded on MC 1.21.1-26.2. */
    private static final class Bed26_3 {
        private static final net.minecraft.world.level.block.AbstractBedBlock BED =
                (net.minecraft.world.level.block.AbstractBedBlock) BlockStateUtils.getBlockOwner(
                        BlockStateUtils.blockDataToBlockState(Bukkit.createBlockData("minecraft:brown_bed")));
        private static final Map<Direction, BlockState> STATES = new EnumMap<>(Direction.class);

        static {
            for (Direction facing : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                STATES.put(facing, (BlockState) BlockStateUtils.blockDataToBlockState(
                        Bukkit.createBlockData("minecraft:brown_bed[facing=" + facing.name().toLowerCase(Locale.ROOT)
                                + ",part=head,occupied=false]")));
            }
        }

        static Object rule(Object level, Object pos) {
            return BED.getBedRule((Level) level, (BlockPos) pos);
        }

        static boolean destroyOnUse(Object rule) {
            return ((net.minecraft.world.attribute.BedRule) rule).destroyOnUse();
        }

        static boolean canSleep(Object rule, Object level) {
            return ((net.minecraft.world.attribute.BedRule) rule).canSleep((Level) level);
        }

        static Object sleep(Object actor, Direction facing, Object level, Object pos, Object rule) {
            return ((ServerPlayer) actor).startSleepInBed(
                    BED, STATES.get(facing), (net.minecraft.world.attribute.BedRule) rule, (BlockPos) pos, false);
        }
    }

    public static final class Start {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object pos, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[0] instanceof BiFunction fn ? (Boolean) fn.apply(raw, pos) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean result, @Advice.Return(readOnly = false) boolean returned) {
            if (result != null) {
                returned = result;
            }
        }
    }

    public static final class VoidStart {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object pos, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[0] instanceof BiFunction fn && fn.apply(raw, pos) != null;
        }
    }

    public static final class PosOneArg {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object pos, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[1] instanceof BiFunction fn ? (Boolean) fn.apply(raw, pos) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean result, @Advice.Return(readOnly = false) boolean returned) {
            if (result != null) {
                returned = result;
            }
        }
    }

    public static final class VoidPosOneArg {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object pos, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[1] instanceof BiFunction fn && fn.apply(raw, pos) != null;
        }
    }

    public static final class PosTwoArg {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object raw, @Advice.Argument(1) Object pos, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[1] instanceof BiFunction fn ? (Boolean) fn.apply(raw, pos) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean result, @Advice.Return(readOnly = false) boolean returned) {
            if (result != null) {
                returned = result;
            }
        }
    }

    public static final class VoidPosTwoArg {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @Advice.Argument(1) Object pos, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[1] instanceof BiFunction fn && fn.apply(raw, pos) != null;
        }
    }

    public static final class Exists {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object raw, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[2] instanceof Function valid ? (Boolean) valid.apply(raw) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean result, @Advice.Return(readOnly = false) boolean returned) {
            if (result != null) {
                returned = result;
            }
        }
    }

    public static final class Facing {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Object enter(@Advice.This Object raw, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[3] instanceof Function facing ? facing.apply(raw) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Object result,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object returned) {
            if (result != null) {
                returned = result;
            }
        }
    }

    public static final class Tick {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object raw,
                                @Advice.FieldValue("sleepCounter") int sleepCounter,
                                @NativeHookInstaller.HookSlot int slot) {
            if (sleepCounter == 0 || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            if (callbacks instanceof Object[] table && table[4] instanceof Consumer tick) {
                tick.accept(raw);
            }
        }
    }
}
