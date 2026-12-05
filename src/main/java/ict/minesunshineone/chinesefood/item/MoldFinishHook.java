package ict.minesunshineone.chinesefood.item;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** A tool finishes through the native use timer but returns the exact original stack, including all components. */
public final class MoldFinishHook implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    public MoldFinishHook() {
        try {
            Class<?> stack = Class.forName("net.minecraft.world.item.ItemStack");
            stack.getMethod("finishUsingItem", Class.forName("net.minecraft.world.level.Level"), Class.forName("net.minecraft.world.entity.LivingEntity"));
            Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack").getMethod("asBukkitCopy", Class.forName("net.minecraft.world.item.ItemInstance"));
            Class.forName("net.minecraft.world.entity.Entity").getMethod("getBukkitEntity");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native mooncake mold use signatures changed", error); }
        Instrumentation agent;
        try { agent = ByteBuddyAgent.getInstrumentation(); } catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
        instrumentation = agent;
        AtomicReference<Throwable> failure = new AtomicReference<>(); AtomicBoolean applied = new AtomicBoolean();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                          net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.set(true); }
                }).type(named("net.minecraft.world.item.ItemStack"))
                .transform((builder, type, loader, module, domain) -> builder.visit(Advice.to(FinishAdvice.class).on(named("finishUsingItem").and(takesArguments(2)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.get()) {
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native mooncake mold use hook was not installed", failure.get());
        }
    }
    @Override public void close() { if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native mooncake mold hook reset rejected"); }
    public static final class FinishAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object nativeStack, @Advice.Argument(1) Object nativeActor) throws ReflectiveOperationException {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin"); if (plugin == null || !plugin.isEnabled()) return false;
            Object callback = plugin.getClass().getMethod("ictMooncakeMoldFinish").invoke(plugin); if (!(callback instanceof BiFunction function)) return false;
            Object actor = Class.forName("net.minecraft.world.entity.Entity").getMethod("getBukkitEntity").invoke(nativeActor);
            if (!(actor instanceof LivingEntity)) return false;
            ItemStack used = (ItemStack) Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack").getMethod("asBukkitCopy", Class.forName("net.minecraft.world.item.ItemInstance")).invoke(null, nativeStack);
            return Boolean.TRUE.equals(function.apply(actor, used));
        }
        @Advice.OnMethodExit
        public static void exit(@Advice.This Object nativeStack, @Advice.Enter boolean handled,
                                @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) { if (handled) result = nativeStack; }
    }
}
