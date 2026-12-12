package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.entity.YellowCroakers;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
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
    static final String KEY_GAMEPLAY = "chinesefood:croaker_gameplay";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface TargetClass { }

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

    /** Per-thread schooling scope state: clears ThreadLocal entry when outermost scope exits. */
    private static final class SchoolState implements AutoCloseable {
        private final ThreadLocal<SchoolState> owner;
        int depth;
        int markMask;

        SchoolState(ThreadLocal<SchoolState> owner) {
            this.owner = owner;
        }

        void enter(boolean mark) {
            if (this.depth < 32) {
                int bit = 1 << this.depth;
                if (mark) {
                    this.markMask |= bit;
                } else {
                    this.markMask &= ~bit;
                }
            }
            this.depth++;
        }

        boolean active() {
            return this.depth > 0 && this.depth <= 32;
        }

        boolean currentMark() {
            return (this.markMask & (1 << (this.depth - 1))) != 0;
        }

        @Override
        public void close() {
            if (this.depth > 0) {
                this.depth--;
            }
            if (this.depth == 0) {
                this.owner.remove();
            }
        }
    }

    private final JavaPlugin plugin;
    private final ThreadLocal<SchoolState> school = new ThreadLocal<>();
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private final int slot;
    private final Object[] bundle;
    private volatile boolean closed;

    CroakerGameplayCompat(JavaPlugin plugin) {
        this.plugin = plugin;
        Class<?> fish = EntityClassResolver.abstractSchoolingFish();
        String[] lambdaNames;
        Class<?> goalClass;
        try {
            goalClass = Class.forName("net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal");
            goalClass.getDeclaredField("mob");
            goalClass.getDeclaredMethod("canUse");
            goalClass.getDeclaredMethod("canContinueToUse");
            lambdaNames = findFlockLambdas(goalClass, fish);
            Class.forName("net.minecraft.world.entity.Mob").getDeclaredMethod("getPickResult");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native fish gameplay signatures changed", error);
        }

        this.serverLoader = goalClass.getClassLoader();
        this.slot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_GAMEPLAY);
        Function<Object, Object> boundPick = this::pick;
        Function<Object, AutoCloseable> boundScope = this::scope;
        Predicate<Object> boundCandidate = this::candidate;
        Predicate<Object> boundLeader = this::sameLeader;
        this.bundle = new Object[] {boundPick, boundScope, boundCandidate, boundLeader};
        NativeHookInstaller.bindSlot(this.serverLoader, this.slot, this.bundle);
        int boundSlot = this.slot;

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
                        ? builder.visit(Advice.withCustomMapping()
                                .bind(HookSlot.class, boundSlot).bind(TargetClass.class, COD_CLASS)
                                .to(Pick.class).on(named("getPickResult").and(takesArguments(0))))
                        : builder.visit(Advice.withCustomMapping()
                                        .bind(HookSlot.class, boundSlot).bind(TargetClass.class, COD_CLASS)
                                        .to(Scope.class).on(named("canUse").and(takesArguments(0))))
                                .visit(Advice.withCustomMapping()
                                        .bind(HookSlot.class, boundSlot)
                                        .to(Candidate.class).on(namedOneOf(lambdaNames).and(takesArguments(1))))
                                .visit(Advice.withCustomMapping()
                                        .bind(HookSlot.class, boundSlot).bind(TargetClass.class, COD_CLASS)
                                        .to(Continue.class).on(named("canContinueToUse").and(takesArguments(0)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.containsAll(targets)) {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native croaker gameplay hooks not installed", failure.get());
        }
    }

    private static String[] findFlockLambdas(Class<?> goalClass, Class<?> fishClass) throws NoSuchMethodException {
        List<String> names = new ArrayList<>();
        for (Method method : goalClass.getDeclaredMethods()) {
            if (method.getName().startsWith("lambda$canUse$")
                    && method.getParameterCount() == 1
                    && method.getParameterTypes()[0] == fishClass
                    && method.getReturnType() == boolean.class) {
                names.add(method.getName());
            }
        }
        if (names.isEmpty()) {
            throw new NoSuchMethodException("FollowFlockLeaderGoal canUse predicate lambda");
        }
        return names.toArray(String[]::new);
    }

    private static boolean cod(Object raw) {
        return raw != null && raw.getClass() == COD_CLASS;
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
        SchoolState state = this.school.get();
        if (state == null) {
            state = new SchoolState(this.school);
            this.school.set(state);
        }
        state.enter(mark);
        return state;
    }

    private boolean candidate(Object raw) {
        if (this.closed || !this.plugin.isEnabled()) {
            return true;
        }
        SchoolState state = this.school.get();
        return state == null || !state.active() || !cod(raw) || (owned(raw) && yellow(raw) == state.currentMark());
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

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.school.remove();
        NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.bundle);
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Croaker gameplay hook reset rejected");
        }
    }

    public static final class Pick {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result,
                                @HookSlot int slot,
                                @TargetClass Class<?> codClass) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || actor == null
                    || actor.getClass() != codClass) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[0] instanceof Function pick) {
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
        public static AutoCloseable enter(@Advice.FieldValue("mob") Object actor,
                                          @HookSlot int slot,
                                          @TargetClass Class<?> codClass) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || actor == null
                    || actor.getClass() != codClass) {
                return null;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            return raw instanceof Object[] hooks && hooks[1] instanceof Function scope
                    ? (AutoCloseable) scope.apply(actor)
                    : null;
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
        public static void exit(@Advice.Argument(0) Object candidate,
                                @Advice.Return(readOnly = false) boolean result,
                                @HookSlot int slot) {
            if (!result || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[2] instanceof Predicate predicate) {
                result = predicate.test(candidate);
            }
        }
    }

    public static final class Continue {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.FieldValue("mob") Object actor,
                                @Advice.Return(readOnly = false) boolean result,
                                @HookSlot int slot,
                                @TargetClass Class<?> codClass) {
            if (!result || (NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || actor == null
                    || actor.getClass() != codClass) {
                return;
            }
            Object raw = NativeHookRegistry.getSlot(slot);
            if (raw instanceof Object[] hooks && hooks[3] instanceof Predicate predicate) {
                result = predicate.test(actor);
            }
        }
    }
}
