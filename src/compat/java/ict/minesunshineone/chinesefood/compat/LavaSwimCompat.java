package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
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
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Multi-version (1.21.1-26.3) lava swimming fluid override & ByteBuddy hooks via NativeHookRegistry. */
final class LavaSwimCompat implements CompatBridge.LavaSwimService {
    static final String KEY_LAVA_SWIM = "chinesefood:lava_swim";
    private static final double MOVING_SQUARED = 0.001;
    private static final MethodHandle KNOWN_MOVEMENT = resolveKnownMovement();

    private final Object lock = new Object();
    private ClassLoader serverLoader;
    private Field gateField;
    private BooleanSupplier activeSupplier;
    private BiFunction<Object, String, Object> boundCallback;
    private boolean gateActive;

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
            case "getFluidHeight" -> (double) fluid.getHeight(world, pos);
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
            if (this.boundCallback == null || this.gateField == null || this.serverLoader == null) {
                return;
            }
            boolean want = this.activeSupplier != null && this.activeSupplier.getAsBoolean();
            if (want == this.gateActive) {
                return;
            }
            if (want) {
                NativeHookInstaller.bind(this.serverLoader, KEY_LAVA_SWIM, this.boundCallback);
                setGate(true);
            } else {
                setGate(false);
                NativeHookInstaller.unbind(this.serverLoader, KEY_LAVA_SWIM, this.boundCallback);
            }
            this.gateActive = want;
        }
    }

    private void setGate(boolean value) {
        try {
            this.gateField.setBoolean(null, value);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Cannot update LavaSwimGate.active", error);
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
        ClassLoader loader = Entity.class.getClassLoader();
        Class<?> injectedGate = NativeHookInstaller.injectClass(loader, LavaSwimGate.class);
        Field activeField;
        try {
            activeField = injectedGate.getField("active");
        } catch (NoSuchFieldException error) {
            throw new IllegalStateException("Injected LavaSwimGate missing active field", error);
        }
        NativeHookInstaller.ensureRegistryInjected(loader);
        BiFunction<Object, String, Object> bound = (actor, method) ->
                active.getAsBoolean() ? callback.apply(actor, method) : null;
        synchronized (this.lock) {
            this.serverLoader = loader;
            this.gateField = activeField;
            this.activeSupplier = active;
            this.boundCallback = bound;
            this.gateActive = false;
            setGate(false);
        }
        syncActive();

        Instrumentation instrumentation = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        ResettableClassFileTransformer transformer = new AgentBuilder.Default()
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
                .type(namedOneOf("net.minecraft.world.entity.Entity", "net.minecraft.world.entity.player.Player"))
                .transform((builder, type, loaderArg, module, domain) -> type.getName().endsWith(".Player")
                        ? builder.visit(Advice.to(BooleanAdvice.class).on(named("isSwimming").and(takesArguments(0))))
                        : builder.visit(Advice.to(BooleanAdvice.class).on(namedOneOf("isInWater", "isInLava").and(takesArguments(0))))
                                .visit(Advice.to(HeightAdvice.class).on(named("getFluidHeight").and(takesArguments(1))))
                                .visit(Advice.to(TickAdvice.class).on(named("tick").and(takesArguments(0)))))
                .installOn(instrumentation);
        if (failure.get() != null
                || !applied.containsAll(Set.of("net.minecraft.world.entity.Entity", "net.minecraft.world.entity.player.Player"))) {
            deactivate(loader, bound);
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native lava swimming hooks were not installed", failure.get());
        }
        return () -> {
            deactivate(loader, bound);
            if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
                throw new IllegalStateException("Native lava swimming reset rejected");
            }
        };
    }

    private void deactivate(ClassLoader loader, BiFunction<Object, String, Object> bound) {
        synchronized (this.lock) {
            if (this.boundCallback == bound) {
                if (this.gateField != null) {
                    setGate(false);
                }
                this.gateActive = false;
                this.boundCallback = null;
                this.activeSupplier = null;
            }
            NativeHookInstaller.unbind(loader, KEY_LAVA_SWIM, bound);
        }
    }

    public static final class BooleanAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object actor, @Advice.Origin("#m") String method) {
            if (!LavaSwimGate.active) {
                return null;
            }
            Object callback = NativeHookRegistry.get("chinesefood:lava_swim");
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
        public static Double enter(@Advice.This Object actor) {
            if (!LavaSwimGate.active) {
                return null;
            }
            Object callback = NativeHookRegistry.get("chinesefood:lava_swim");
            return callback instanceof BiFunction function ? (Double) function.apply(actor, "getFluidHeight") : null;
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
        public static void exit(@Advice.This Object actor) {
            if (!LavaSwimGate.active) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:lava_swim");
            if (callback instanceof BiFunction function) {
                function.apply(actor, "tick");
            }
        }
    }
}
