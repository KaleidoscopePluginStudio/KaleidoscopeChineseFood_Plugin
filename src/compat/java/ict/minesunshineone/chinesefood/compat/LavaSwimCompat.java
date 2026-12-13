package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Multi-version (1.21.1-26.3) lava swimming fluid override & ByteBuddy hooks via NativeHookRegistry dynamic slot. */
final class LavaSwimCompat implements CompatBridge.LavaSwimService {
    static final String KEY_LAVA_SWIM = "chinesefood:lava_swim";
    private static final double MOVING_SQUARED = 0.001;
    private static final MethodHandle KNOWN_MOVEMENT = resolveKnownMovement();

    private final Object lock = new Object();
    private NativeHookInstaller.SlottedHook activeHook;
    private BooleanSupplier activeSupplier;

    private static MethodHandle resolveKnownMovement() {
        try {
            return MethodHandles.publicLookup().findVirtual(
                    ServerPlayer.class, "getKnownMovement", MethodType.methodType(Vec3.class));
        } catch (ReflectiveOperationException absentOn1211) {
            return null;
        }
    }

    @Override
    public Object nativeOverride(Set<UUID> users, Object rawActor, String method) {
        Entity nativeActor = (Entity) rawActor;
        if (!users.contains(nativeActor.getUUID())) {
            return null;
        }
        if ("isInLava".equals(method)) {
            return false;
        }
        if (!(nativeActor.getBukkitEntity() instanceof LivingEntity actor) || !Bukkit.isOwnedByCurrentRegion(actor)) {
            return null;
        }
        Location location = actor.getLocation();
        if (!Bukkit.isOwnedByCurrentRegion(location)
                || !actor.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return null;
        }
        Level world = nativeActor.level();
        BlockPos pos = nativeActor.blockPosition();
        FluidState fluid = world.getFluidState(pos);
        if (!fluid.is(FluidTags.LAVA)) {
            return null;
        }
        return switch (method) {
            case "isInWater" -> true;
            case "isSwimming" -> moving(nativeActor, actor);
            case "getFluidHeight:water" -> (double) fluid.getHeight(world, pos);
            case "getFluidHeight:lava" -> 0.0d;
            case "tick" -> {
                actor.setFallDistance(0);
                yield null;
            }
            default -> throw new IllegalArgumentException("Unknown lava swimming hook: " + method);
        };
    }

    private static boolean moving(Entity nativeActor, LivingEntity actor) {
        if (actor.getVelocity().lengthSquared() > MOVING_SQUARED) {
            return true;
        }
        if (KNOWN_MOVEMENT != null && nativeActor instanceof ServerPlayer player && !actor.isInsideVehicle()) {
            try {
                Vec3 movement = (Vec3) KNOWN_MOVEMENT.invokeExact(player);
                return movement.lengthSqr() > MOVING_SQUARED;
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot read ServerPlayer.getKnownMovement", error);
            }
        }
        return false;
    }

    @Override
    public void syncActive() {
        synchronized (this.lock) {
            if (this.activeHook != null) {
                this.activeHook.setActive(this.activeSupplier != null && this.activeSupplier.getAsBoolean());
            }
        }
    }

    @Override
    public AutoCloseable installHooks(BooleanSupplier active, BiFunction<Object, String, Object> callback) {
        try {
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
            for (String name : List.of("isInWater", "isInLava", "tick")) {
                entity.getDeclaredMethod(name);
            }
            entity.getDeclaredMethod("getFluidHeight", Class.forName("net.minecraft.tags.TagKey"));
            Class.forName("net.minecraft.world.entity.player.Player").getDeclaredMethod("isSwimming");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native lava swimming signatures changed", error);
        }
        BiFunction<Object, String, Object> bound = (actor, method) ->
                active.getAsBoolean() ? callback.apply(actor, method) : null;
        NativeHookInstaller.SlottedHook installed = NativeHookInstaller.installSlotted(
                Entity.class.getClassLoader(),
                KEY_LAVA_SWIM,
                bound,
                namedOneOf("net.minecraft.world.entity.Entity", "net.minecraft.world.entity.player.Player"),
                2,
                false,
                active.getAsBoolean(),
                slot -> (builder, type, loaderArg, module, domain) -> type.getName().endsWith(".Player")
                        ? builder.visit(NativeHookInstaller.adviceForSlot(BooleanAdvice.class, slot)
                                .on(named("isSwimming").and(takesArguments(0))))
                        : builder.visit(NativeHookInstaller.adviceForSlot(BooleanAdvice.class, slot)
                                        .on(namedOneOf("isInWater", "isInLava").and(takesArguments(0))))
                                .visit(NativeHookInstaller.adviceForSlot(HeightAdvice.class, slot)
                                        .on(named("getFluidHeight").and(takesArguments(1))))
                                .visit(NativeHookInstaller.adviceForSlot(TickAdvice.class, slot)
                                        .on(named("tick").and(takesArguments(0)))));
        synchronized (this.lock) {
            this.activeHook = installed;
            this.activeSupplier = active;
        }
        return () -> {
            synchronized (this.lock) {
                if (this.activeHook == installed) {
                    this.activeHook = null;
                    this.activeSupplier = null;
                }
            }
            installed.close();
        };
    }

    public static final class BooleanAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object actor, @Advice.Origin("#m") String method, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || !(actor instanceof net.minecraft.world.entity.LivingEntity)) {
                return null;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof BiFunction function ? (Boolean) function.apply(actor, method) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean override, @Advice.Return(readOnly = false) boolean result) {
            if (override != null) {
                result = override;
            }
        }
    }

    public static final class HeightAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Double enter(@Advice.This Object actor,
                                   @Advice.Argument(0) Object tag,
                                   @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || !(actor instanceof net.minecraft.world.entity.LivingEntity)) {
                return null;
            }
            String key;
            if (tag == FluidTags.WATER) {
                key = "getFluidHeight:water";
            } else if (tag == FluidTags.LAVA) {
                key = "getFluidHeight:lava";
            } else {
                return null;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof BiFunction function ? (Double) function.apply(actor, key) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Double override, @Advice.Return(readOnly = false) double result) {
            if (override != null) {
                result = override;
            }
        }
    }

    public static final class TickAdvice {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || !(actor instanceof net.minecraft.world.entity.LivingEntity)) {
                return;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            if (callback instanceof BiFunction function) {
                function.apply(actor, "tick");
            }
        }
    }
}
