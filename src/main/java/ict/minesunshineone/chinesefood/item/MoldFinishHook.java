package ict.minesunshineone.chinesefood.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** A tool finishes through the native use timer but returns the exact original stack, including all components. */
public final class MoldFinishHook implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;

    public MoldFinishHook() {
        try {
            net.minecraft.world.item.ItemStack.class.getMethod("finishUsingItem", Level.class, net.minecraft.world.entity.LivingEntity.class);
        } catch (NoSuchMethodException error) {
            throw new IllegalStateException("Native mooncake mold use signatures changed", error);
        }
        Instrumentation agent;
        try { agent = ByteBuddyAgent.getInstrumentation(); } catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
        this.instrumentation = agent;
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean applied = new AtomicBoolean();
        this.transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                          net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.set(true); }
                }).type(named("net.minecraft.world.item.ItemStack"))
                .transform((builder, type, loader, module, domain) -> builder.visit(Advice.to(FinishAdvice.class).on(named("finishUsingItem").and(takesArguments(2)))))
                .installOn(this.instrumentation);
        if (failure.get() != null || !applied.get()) {
            this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native mooncake mold use hook was not installed", failure.get());
        }
    }

    @Override
    public void close() {
        if (!this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Native mooncake mold hook reset rejected");
        }
    }

    public static final class FinishAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This net.minecraft.world.item.ItemStack nativeStack,
                                    @Advice.Argument(1) Entity nativeActor) {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if (plugin == null || !plugin.isEnabled() || !(plugin instanceof Function getter)) {
                return false;
            }
            Object callback = getter.apply("ictMooncakeMoldFinish");
            if (!(callback instanceof BiFunction function)) {
                return false;
            }
            org.bukkit.entity.Entity actor = nativeActor.getBukkitEntity();
            if (!(actor instanceof LivingEntity)) {
                return false;
            }
            ItemStack used = CraftItemStack.asBukkitCopy(nativeStack);
            return Boolean.TRUE.equals(function.apply(actor, used));
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.This Object nativeStack, @Advice.Enter boolean handled,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            if (handled) {
                result = nativeStack;
            }
        }
    }
}
