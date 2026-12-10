package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.entity.YellowCroakers;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.plugin.java.JavaPlugin;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.none;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Reuses native pick transactions and the original bounded flock query across MC 1.21.1-26.3. */
final class CroakerGameplayCompat implements AutoCloseable {
    static final String KEY_PICK = "chinesefood:croaker_pick";
    static final String KEY_SCOPE = "chinesefood:croaker_school_scope";
    static final String KEY_CANDIDATE = "chinesefood:croaker_school_candidate";
    static final String KEY_LEADER = "chinesefood:croaker_school_leader";

    private static final Class<?> COD_CLASS = EntityClassResolver.cod();
    private static final MethodHandle OWNED;
    private static final MethodHandle LEADER;
    private static final MethodHandle STOP;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
            Class<?> fish = EntityClassResolver.abstractSchoolingFish();
            Class<?> tickThread = EntityClassResolver.resolve(
                    "ca.spottedleaf.moonrise.common.util.TickThread",
                    "io.papermc.paper.util.TickThread");
            OWNED = lookup.findStatic(tickThread, "isTickThreadFor", MethodType.methodType(boolean.class, entity))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            Field leaderField = fish.getDeclaredField("leader");
            leaderField.setAccessible(true);
            LEADER = MethodHandles.lookup().unreflectGetter(leaderField)
                    .asType(MethodType.methodType(Object.class, Object.class));
            STOP = lookup.findVirtual(fish, "stopFollowing", MethodType.methodType(void.class))
                    .asType(MethodType.methodType(void.class, Object.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private final JavaPlugin plugin;
    private final ThreadLocal<Boolean> school = new ThreadLocal<>();
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private volatile boolean closed;

    private final Function<Object, Object> boundPick;
    private final Function<Object, AutoCloseable> boundScope;
    private final Predicate<Object> boundCandidate;
    private final Predicate<Object> boundLeader;

    CroakerGameplayCompat(JavaPlugin plugin) {
        this.plugin = plugin;
        Class<?> fish = EntityClassResolver.abstractSchoolingFish();
        String lambdaName;
        Class<?> goalClass;
        try {
            goalClass = Class.forName("net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal");
            goalClass.getDeclaredField("mob");
            goalClass.getDeclaredMethod("canUse");
            goalClass.getDeclaredMethod("canContinueToUse");
            lambdaName = findFlockLambda(goalClass, fish);
            Class.forName("net.minecraft.world.entity.Mob").getDeclaredMethod("getPickResult");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native fish gameplay signatures changed", error);
        }

        this.serverLoader = goalClass.getClassLoader();
        this.boundPick = this::pick;
        this.boundScope = this::scope;
        this.boundCandidate = this::candidate;
        this.boundLeader = this::sameLeader;

        NativeHookInstaller.bind(this.serverLoader, KEY_PICK, this.boundPick);
        NativeHookInstaller.bind(this.serverLoader, KEY_SCOPE, this.boundScope);
        NativeHookInstaller.bind(this.serverLoader, KEY_CANDIDATE, this.boundCandidate);
        NativeHookInstaller.bind(this.serverLoader, KEY_LEADER, this.boundLeader);

        this.agent = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        Set<String> targets = Set.of(
                "net.minecraft.world.entity.Mob",
                "net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal");
        this.transformer = new AgentBuilder.Default(new ByteBuddy().ignore(none()))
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
                .transform((builder, type, loader, module, domain) -> type.getName().endsWith("Mob")
                        ? builder.visit(Advice.to(Pick.class).on(named("getPickResult").and(takesArguments(0))))
                        : builder.visit(Advice.to(Scope.class).on(named("canUse").and(takesArguments(0))))
                                .visit(Advice.to(Candidate.class).on(named(lambdaName).and(takesArguments(1))))
                                .visit(Advice.to(Continue.class).on(named("canContinueToUse").and(takesArguments(0)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.containsAll(targets)) {
            unbind();
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native croaker gameplay hooks not installed", failure.get());
        }
    }

    private static String findFlockLambda(Class<?> goalClass, Class<?> fishClass) throws NoSuchMethodException {
        for (Method method : goalClass.getDeclaredMethods()) {
            if (method.getName().startsWith("lambda$canUse$")
                    && method.getParameterCount() == 1
                    && method.getParameterTypes()[0] == fishClass
                    && method.getReturnType() == boolean.class) {
                return method.getName();
            }
        }
        throw new NoSuchMethodException("FollowFlockLeaderGoal canUse predicate lambda");
    }

    private static boolean cod(Object raw) {
        return raw != null && COD_CLASS.isInstance(raw);
    }

    private static boolean owned(Object raw) {
        try {
            return (boolean) OWNED.invokeExact(raw);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot test fish region ownership", error);
        }
    }

    private static boolean yellow(Object raw) {
        return YellowCroakers.isYellow(EntityProxy.INSTANCE.getBukkitEntity(raw));
    }

    private static Object leader(Object raw) {
        try {
            return LEADER.invokeExact(raw);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read native school leader", error);
        }
    }

    private Object pick(Object raw) {
        if (this.closed || !this.plugin.isEnabled() || !cod(raw) || !owned(raw) || !yellow(raw)) {
            return null;
        }
        Item result = Item.byId(Key.of(YellowCroakers.ID + "_spawn_egg"));
        return result == null || result.isEmpty() ? Item.empty().minecraftItem() : result.minecraftItem();
    }

    private AutoCloseable scope(Object raw) {
        if (this.closed || !this.plugin.isEnabled() || !cod(raw) || !owned(raw)) {
            return null;
        }
        boolean mark = yellow(raw);
        Object current = leader(raw);
        if (cod(current) && owned(current) && mark != yellow(current)) {
            try {
                STOP.invokeExact(raw);
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot detach a mixed fish school", error);
            }
        }
        Boolean previous = this.school.get();
        this.school.set(mark);
        return () -> {
            if (previous == null) {
                this.school.remove();
            } else {
                this.school.set(previous);
            }
        };
    }

    private boolean candidate(Object raw) {
        Boolean mark = this.school.get();
        return this.closed || !this.plugin.isEnabled() || mark == null || !cod(raw) || (owned(raw) && yellow(raw) == mark);
    }

    private boolean sameLeader(Object raw) {
        if (this.closed || !this.plugin.isEnabled() || !cod(raw)) {
            return true;
        }
        if (!owned(raw)) {
            return false;
        }
        Object current = leader(raw);
        return !cod(current) || (owned(current) && yellow(raw) == yellow(current));
    }

    private void unbind() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_PICK, this.boundPick);
        NativeHookInstaller.unbind(this.serverLoader, KEY_SCOPE, this.boundScope);
        NativeHookInstaller.unbind(this.serverLoader, KEY_CANDIDATE, this.boundCandidate);
        NativeHookInstaller.unbind(this.serverLoader, KEY_LEADER, this.boundLeader);
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.school.remove();
        unbind();
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Croaker gameplay hook reset rejected");
        }
    }

    public static final class Pick {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            if (actor == null || !actor.getClass().getName().endsWith(".Cod")) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_pick");
            if (callback instanceof Function pick) {
                Object value = pick.apply(actor);
                if (value != null) {
                    result = value;
                }
            }
        }
    }

    public static final class Scope {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static AutoCloseable enter(@Advice.FieldValue("mob") Object actor) {
            if (actor == null || !actor.getClass().getName().endsWith(".Cod")) {
                return null;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_school_scope");
            return callback instanceof Function scope ? (AutoCloseable) scope.apply(actor) : null;
        }

        @Advice.OnMethodExit(onThrowable = Throwable.class)
        public static void exit(@Advice.Enter AutoCloseable scope) throws Exception {
            if (scope != null) {
                scope.close();
            }
        }
    }

    public static final class Candidate {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Argument(0) Object candidate, @Advice.Return(readOnly = false) boolean result) {
            if (!result) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_school_candidate");
            if (callback instanceof Predicate predicate) {
                result = predicate.test(candidate);
            }
        }
    }

    public static final class Continue {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.FieldValue("mob") Object actor, @Advice.Return(readOnly = false) boolean result) {
            if (!result || actor == null || !actor.getClass().getName().endsWith(".Cod")) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:croaker_school_leader");
            if (callback instanceof Predicate predicate) {
                result = predicate.test(actor);
            }
        }
    }
}
