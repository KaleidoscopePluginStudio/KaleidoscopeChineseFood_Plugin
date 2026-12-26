package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import org.bukkit.entity.Snowball;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Multi-version Snowball / Firecracker projectile hooks via EntityClassResolver & NativeHookRegistry. */
final class FirecrackerCompat implements CompatBridge.FirecrackerService {
    static final String KEY_HOOK = "chinesefood:firecracker";

    private static final Class<?> SNOWBALL_CLASS = EntityClassResolver.snowball();
    private static final MethodHandle SUPER_HIT;
    private static final MethodHandle HIT_CANCELLED;

    static {
        try {
            SUPER_HIT = MethodHandles.privateLookupIn(SNOWBALL_CLASS, MethodHandles.lookup())
                    .findSpecial(Projectile.class, "onHit", MethodType.methodType(void.class, HitResult.class), SNOWBALL_CLASS)
                    .asType(MethodType.methodType(void.class, Object.class, Object.class));
            HIT_CANCELLED = MethodHandles.privateLookupIn(Projectile.class, MethodHandles.lookup())
                    .findGetter(Projectile.class, "hitCancelled", boolean.class)
                    .asType(MethodType.methodType(boolean.class, Object.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    @Override
    public void shootFromRotation(Snowball ball, Object nativeActor, float pitch, float yaw) {
        ((Projectile) BukkitAdaptor.adapt(ball).minecraftEntity())
                .shootFromRotation((Entity) nativeActor, pitch, yaw, 0.0f, 1.5f, 1.0f);
    }

    @Override
    public boolean dispatchSuperHit(Object raw, Object result) {
        try {
            SUPER_HIT.invokeExact(raw, result);
            return (boolean) HIT_CANCELLED.invokeExact(raw);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot dispatch native firecracker hit", error);
        }
    }

    @Override
    public AutoCloseable installHooks(BooleanSupplier enabled, BiPredicate<Object, Object> hit, Predicate<Object> skipEntityHit) {
        String snowballName = SNOWBALL_CLASS.getName();
        ClassLoader serverLoader = SNOWBALL_CLASS.getClassLoader();
        BiPredicate<Object, Object> boundHit = (raw, result) -> enabled.getAsBoolean() && hit.test(raw, result);
        Predicate<Object> boundSkip = raw -> enabled.getAsBoolean() && skipEntityHit.test(raw);
        Object[] callbacks = new Object[] { boundHit, boundSkip };
        int slot = NativeHookInstaller.allocateSlot(serverLoader, KEY_HOOK);
        NativeHookInstaller.bindSlot(serverLoader, slot, callbacks);
        NativeHookInstaller.InstalledHook hook;
        try {
            hook = NativeHookInstaller.retransform(
                    "Native firecracker hit",
                    named(snowballName),
                    1,
                    (builder, type, loader, module, domain) -> builder
                            .visit(NativeHookInstaller.adviceForSlot(Hit.class, slot)
                                    .on(named("onHit").and(takesArguments(1))))
                            .visit(NativeHookInstaller.adviceForSlot(EntityHit.class, slot)
                                    .on(named("onHitEntity").and(takesArguments(1)))));
        } catch (Throwable error) {
            NativeHookInstaller.unbindSlot(serverLoader, slot, callbacks);
            throw error;
        }
        return () -> {
            try {
                hook.close();
            } finally {
                NativeHookInstaller.unbindSlot(serverLoader, slot, callbacks);
            }
        };
    }

    public static final class Hit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw,
                                    @Advice.Argument(0) Object result,
                                    @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[0] instanceof BiPredicate hit && hit.test(raw, result);
        }
    }

    public static final class EntityHit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[1] instanceof Predicate hit && hit.test(raw);
        }
    }
}
