package ict.minesunshineone.addons.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** JDK callback types cross plugin loaders; the native interceptor never links an addon class. */
public final class NativeConsumptionBridge implements AutoCloseable {
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface Owner { }

    private record Handler(Plugin plugin, BiConsumer<LivingEntity, ItemStack> callback) { }

    private record PluginHooks(
            Method dispatcher,
            Method handler,
            Method nesting,
            Method gate,
            Method after,
            Method lunchBag,
            Method before
    ) { }

    private static final ClassValue<PluginHooks> HOOKS = new ClassValue<>() {
        @Override
        protected PluginHooks computeValue(Class<?> type) {
            return new PluginHooks(
                    findPublicMethod(type, "ictNativeConsumptionDispatcher"),
                    findPublicMethod(type, "ictNativeConsumptionHandler"),
                    findPublicMethod(type, "ictNativeConsumptionNesting"),
                    findPublicMethod(type, "ictNativeConsumptionGate"),
                    findPublicMethod(type, "ictNativeConsumptionAfter"),
                    findPublicMethod(type, "ictLunchBagHandler"),
                    findPublicMethod(type, "ictNativeConsumptionBefore")
            );
        }
    };

    private final Plugin owner;
    private final BiConsumer<LivingEntity, ItemStack> callback;
    private final Control control;
    private volatile boolean closed;

    private NativeConsumptionBridge(Plugin owner, BiConsumer<LivingEntity, ItemStack> callback, Control control) {
        this.owner = owner; this.callback = callback; this.control = control;
    }

    private static Method findPublicMethod(Class<?> type, String name) {
        try {
            return type.getMethod(name);
        } catch (NoSuchMethodException missing) {
            return null;
        }
    }

    private static boolean candidate(Plugin plugin) { return plugin.getName().startsWith("Kaleidoscope"); }

    private static Object invoke(Plugin plugin, Method method) {
        if (method == null) return null;
        try { return method.invoke(plugin); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot query native consumption bridge in " + plugin.getName(), error); }
    }

    @SuppressWarnings("unchecked")
    private static BiConsumer<LivingEntity, ItemStack> dispatcher() {
        for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
            if (!candidate(plugin)) continue;
            Object value = invoke(plugin, HOOKS.get(plugin.getClass()).dispatcher);
            if (value instanceof BiConsumer<?, ?>) return (BiConsumer<LivingEntity, ItemStack>) value;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<Handler> handlers() {
        List<Handler> handlers = new ArrayList<>();
        for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
            if (!plugin.isEnabled() || !candidate(plugin)) continue;
            Object value = invoke(plugin, HOOKS.get(plugin.getClass()).handler);
            if (value instanceof BiConsumer<?, ?>) handlers.add(new Handler(plugin, (BiConsumer<LivingEntity, ItemStack>) value));
        }
        return List.copyOf(handlers);
    }

    public static NativeConsumptionBridge register(Plugin owner, BiConsumer<LivingEntity, ItemStack> callback) {
        synchronized (Bukkit.getPluginManager()) {
            return new NativeConsumptionBridge(owner, callback, dispatcher() == null ? new Control(owner.getName()) : null);
        }
    }

    public BiConsumer<LivingEntity, ItemStack> nativeDispatcher() { return control != null && control.installed.get() ? control : null; }
    public BiConsumer<LivingEntity, ItemStack> nativeHandler() { return !closed && owner.isEnabled() ? callback : null; }
    public Function<LivingEntity, AutoCloseable> nativeNesting() { return control != null && control.installed.get() ? control::beginNested : null; }
    public BiFunction<LivingEntity, ItemStack, Boolean> nativeGate() { return control != null && control.installed.get() ? control::gate : null; }
    public BiFunction<LivingEntity, ItemStack, Object> nativeEnter() { return control != null && control.installed.get() ? control::enter : null; }

    @SuppressWarnings("unchecked")
    public static AutoCloseable nested(LivingEntity actor) {
        for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
            if (!candidate(plugin)) continue;
            Object value = invoke(plugin, HOOKS.get(plugin.getClass()).nesting);
            if (value instanceof Function<?, ?>) return ((Function<LivingEntity, AutoCloseable>) value).apply(actor);
        }
        return () -> { };
    }

    @Override public void close() {
        synchronized (Bukkit.getPluginManager()) {
            closed = true;
            if (handlers().isEmpty()) {
                BiConsumer<LivingEntity, ItemStack> active = dispatcher();
                if (active instanceof AutoCloseable reset) {
                    try { reset.close(); }
                    catch (Exception error) { throw new IllegalStateException("Could not reset native consumption bridge", error); }
                }
            }
        }
    }

    private static final class Control implements BiConsumer<LivingEntity, ItemStack>, AutoCloseable {
        private final AtomicBoolean installed = new AtomicBoolean(true);
        private final Plugin schedulerOwner = Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("CraftEngine"));
        private final ThreadLocal<Set<UUID>> processing = ThreadLocal.withInitial(HashSet::new);
        private final Instrumentation instrumentation;
        private final ResettableClassFileTransformer transformer;

        AutoCloseable beginNested(LivingEntity actor) {
            Set<UUID> active = processing.get(); boolean added = active.add(actor.getUniqueId());
            return () -> { if (added) active.remove(actor.getUniqueId()); if (active.isEmpty()) processing.remove(); };
        }

        boolean gate(LivingEntity actor, ItemStack food) {
            if (actor instanceof Player) return true;
            if (!Bukkit.isOwnedByCurrentRegion(actor)) return false;
            Set<UUID> active = processing.get(); if (!active.add(actor.getUniqueId())) return true;
            try { return ConsumptionFunctions.run(actor, food); }
            catch (RuntimeException error) { schedulerOwner.getLogger().log(java.util.logging.Level.SEVERE, "CE non-player consume function failed", error); return true; }
            finally { active.remove(actor.getUniqueId()); if (active.isEmpty()) processing.remove(); }
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        Object enter(LivingEntity actor, ItemStack food) {
            if (!installed.get()) return null;
            if (!(actor instanceof Player) && !gate(actor, food)) return Boolean.FALSE;
            Plugin kitchen = Bukkit.getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
            if (kitchen != null && kitchen.isEnabled()) {
                PluginHooks kitchenHooks = HOOKS.get(kitchen.getClass());
                Object lunchBag = invoke(kitchen, kitchenHooks.lunchBag);
                if (lunchBag instanceof BiFunction handler) {
                    Object replacement = handler.apply(actor, food);
                    if (replacement instanceof ItemStack) return replacement;
                }
                Object before = invoke(kitchen, kitchenHooks.before);
                if (before instanceof BiConsumer consumer) consumer.accept(actor, food);
            }
            return null;
        }

        Control(String ownerName) {
            try {
                net.minecraft.world.item.ItemStack.class.getMethod("finishUsingItem", Level.class, net.minecraft.world.entity.LivingEntity.class);
            } catch (NoSuchMethodException error) { throw new IllegalStateException("Native food completion API is unavailable", error); }
            Instrumentation agent;
            try { agent = ByteBuddyAgent.getInstrumentation(); }
            catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
            instrumentation = agent;
            AtomicReference<Throwable> failure = new AtomicReference<>();
            AtomicInteger applied = new AtomicInteger();
            transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                    .with(new AgentBuilder.Listener.Adapter() {
                        @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                        @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                              net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { if (type.getName().equals("net.minecraft.world.item.ItemStack")) applied.incrementAndGet(); }
                    })
                    .type(named("net.minecraft.world.item.ItemStack"))
                    .transform((builder, type, loader, module, domain) -> builder.visit(
                            Advice.withCustomMapping().bind(Owner.class, ownerName).to(FinishAdvice.class)
                                    .on(named("finishUsingItem").and(takesArguments(2)))))
                    .installOn(instrumentation);
            if (failure.get() != null || applied.get() != 1) {
                transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
                throw new IllegalStateException("Native food completion advice was not fully installed", failure.get());
            }
        }

        @SuppressWarnings("unchecked")
        @Override public void accept(LivingEntity actor, ItemStack food) {
            if (!installed.get()) return;
            if (!Bukkit.isOwnedByCurrentRegion(actor)) {
                actor.getScheduler().run(schedulerOwner, task -> accept(actor, food), null); return;
            }
            Set<UUID> active = processing.get();
            if (!active.add(actor.getUniqueId())) return; // Secret-skewer ingredients are explicitly settled by the outer callback.
            try {
                List<Handler> handlers = handlers();
                if (handlers.isEmpty()) return;
                for (Handler handler : handlers) {
                    if (!handler.plugin.isEnabled()) continue;
                    try { handler.callback.accept(actor, food.asOne()); }
                    catch (RuntimeException error) { handler.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Food completion callback failed", error); }
                }
                // Finish-only effects run after every addon has applied the food's effects, regardless of plugin order.
                for (Handler handler : handlers) {
                    if (!handler.plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(actor) || !actor.isValid()) continue;
                    try {
                        Object after = invoke(handler.plugin, HOOKS.get(handler.plugin.getClass()).after);
                        if (after instanceof BiConsumer<?, ?>) ((BiConsumer<LivingEntity, ItemStack>) after).accept(actor, food.asOne());
                    } catch (RuntimeException error) { handler.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Food post-completion callback failed", error); }
                }
            } finally { active.remove(actor.getUniqueId()); if (active.isEmpty()) processing.remove(); }
        }

        @Override public void close() {
            if (!installed.compareAndSet(true, false)) return;
            try {
                if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native advice reset was rejected");
            } catch (RuntimeException error) { installed.set(true); throw error; }
        }
    }

    public static final class FinishAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This net.minecraft.world.item.ItemStack nativeStack,
                                    @Advice.Argument(1) Entity nativeActor,
                                    @Advice.Local("actor") LivingEntity actor,
                                    @Advice.Local("food") ItemStack food,
                                    @Advice.Local("replacement") ItemStack replacement,
                                    @Owner String owner) {
            org.bukkit.entity.Entity bukkit = nativeActor.getBukkitEntity();
            if (bukkit instanceof LivingEntity living) {
                actor = living;
                food = CraftItemStack.asBukkitCopy(nativeStack);
                Plugin plugin = Bukkit.getPluginManager().getPlugin(owner);
                if (plugin instanceof Function getter) {
                    Object callback = getter.apply("ictNativeConsumptionEnter");
                    if (callback instanceof BiFunction enterFn) {
                        Object outcome = enterFn.apply(actor, food);
                        if (Boolean.FALSE.equals(outcome)) return true;
                        if (outcome instanceof ItemStack stack) {
                            replacement = stack;
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This net.minecraft.world.item.ItemStack nativeStack,
                                @Advice.Enter boolean cancelled,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result,
                                @Advice.Local("actor") LivingEntity actor,
                                @Advice.Local("food") ItemStack food,
                                @Advice.Local("replacement") ItemStack replacement,
                                @Owner String owner) {
            if (cancelled) {
                result = replacement == null ? nativeStack : CraftItemStack.asNMSCopy(replacement);
                return;
            }
            if (actor == null || food == null) return;
            // Inlined server code only names server/Bukkit/JDK types; disabled owners retain the shared dispatcher until its last handler closes.
            Plugin plugin = Bukkit.getPluginManager().getPlugin(owner);
            if (plugin instanceof Function getter) {
                Object dispatcher = getter.apply("ictNativeConsumptionDispatcher");
                if (dispatcher instanceof BiConsumer consumer) {
                    consumer.accept(actor, food);
                }
            }
        }
    }
}
