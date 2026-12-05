package ict.minesunshineone.chinesefood.effect;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

public final class LavaSwimHooks implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    public LavaSwimHooks() {
        try {
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
            for (String name : List.of("isInWater", "isInLava", "tick")) entity.getDeclaredMethod(name);
            entity.getDeclaredMethod("getFluidHeight", Class.forName("net.minecraft.tags.TagKey"));
            Class.forName("net.minecraft.world.entity.player.Player").getDeclaredMethod("isSwimming");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native lava swimming signatures changed", error); }
        Instrumentation agent;
        try { agent = ByteBuddyAgent.getInstrumentation(); } catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
        instrumentation = agent;
        AtomicReference<Throwable> failure = new AtomicReference<>(); Set<String> applied = ConcurrentHashMap.newKeySet();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                          net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.add(type.getName()); }
                }).type(namedOneOf("net.minecraft.world.entity.Entity", "net.minecraft.world.entity.player.Player"))
                .transform((builder, type, loader, module, domain) -> type.getName().endsWith(".Player")
                        ? builder.visit(Advice.to(BooleanAdvice.class).on(named("isSwimming").and(takesArguments(0))))
                        : builder.visit(Advice.to(BooleanAdvice.class).on(namedOneOf("isInWater", "isInLava").and(takesArguments(0))))
                            .visit(Advice.to(HeightAdvice.class).on(named("getFluidHeight").and(takesArguments(1))))
                            .visit(Advice.to(TickAdvice.class).on(named("tick").and(takesArguments(0)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.containsAll(Set.of("net.minecraft.world.entity.Entity", "net.minecraft.world.entity.player.Player"))) {
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native lava swimming hooks were not installed", failure.get());
        }
    }
    @Override public void close() { if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native lava swimming reset rejected"); }

    public static final class BooleanAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Boolean enter(@Advice.This Object actor, @Advice.Origin("#m") String method) {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin"); if (plugin == null || !plugin.isEnabled()) return null;
            Object callback = plugin instanceof java.util.function.Function getter ? getter.apply("ictLavaSwim") : null;
            return callback instanceof BiFunction function ? (Boolean) function.apply(actor, method) : null;
        }
        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Boolean override, @Advice.Return(readOnly = false) boolean result) { if (override != null) result = override; }
    }
    public static final class HeightAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Double enter(@Advice.This Object actor) {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin"); if (plugin == null || !plugin.isEnabled()) return null;
            Object callback = plugin instanceof java.util.function.Function getter ? getter.apply("ictLavaSwim") : null;
            return callback instanceof BiFunction function ? (Double) function.apply(actor, "getFluidHeight") : null;
        }
        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Double override, @Advice.Return(readOnly = false) double result) { if (override != null) result = override; }
    }
    public static final class TickAdvice {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object actor) {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin"); if (plugin == null || !plugin.isEnabled()) return;
            Object callback = plugin instanceof java.util.function.Function getter ? getter.apply("ictLavaSwim") : null;
            if (callback instanceof BiFunction function) function.apply(actor, "tick");
        }
    }
}
