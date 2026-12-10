package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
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
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.entity.Snowball;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Multi-version Snowball / Firecracker projectile hooks via EntityClassResolver & NativeHookRegistry. */
final class FirecrackerCompat implements CompatBridge.FirecrackerService {
    static final String KEY_HIT = "chinesefood:firecracker_hit";
    static final String KEY_SKIP_ENTITY = "chinesefood:firecracker_skip_entity_hit";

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
        NativeHookInstaller.bind(serverLoader, KEY_HIT, boundHit);
        NativeHookInstaller.bind(serverLoader, KEY_SKIP_ENTITY, boundSkip);

        Instrumentation instrumentation = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean applied = new AtomicBoolean();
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
                        applied.set(true);
                    }
                })
                .type(named(snowballName))
                .transform((builder, type, loader, module, domain) -> builder
                        .visit(Advice.to(Hit.class).on(named("onHit").and(takesArguments(1))))
                        .visit(Advice.to(EntityHit.class).on(named("onHitEntity").and(takesArguments(1)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.get()) {
            NativeHookInstaller.unbind(serverLoader, KEY_HIT, boundHit);
            NativeHookInstaller.unbind(serverLoader, KEY_SKIP_ENTITY, boundSkip);
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native firecracker hit hook not installed", failure.get());
        }
        return () -> {
            NativeHookInstaller.unbind(serverLoader, KEY_HIT, boundHit);
            NativeHookInstaller.unbind(serverLoader, KEY_SKIP_ENTITY, boundSkip);
            if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
                throw new IllegalStateException("Native firecracker reset rejected");
            }
        };
    }

    public static final class Hit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object result) {
            Object callback = NativeHookRegistry.get("chinesefood:firecracker_hit");
            return callback instanceof BiPredicate hit && hit.test(raw, result);
        }
    }

    public static final class EntityHit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw) {
            Object callback = NativeHookRegistry.get("chinesefood:firecracker_skip_entity_hit");
            return callback instanceof Predicate hit && hit.test(raw);
        }
    }
}
