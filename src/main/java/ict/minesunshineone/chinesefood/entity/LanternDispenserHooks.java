package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Intercept before native slot splitting, so cancellation never guesses a dispenser slot. */
public final class LanternDispenserHooks implements AutoCloseable {
    private final Instrumentation instrumentation;private final ResettableClassFileTransformer transformer;
    public LanternDispenserHooks(){
        try{Class.forName("net.minecraft.core.dispenser.DefaultDispenseItemBehavior");}catch(ClassNotFoundException error){throw new IllegalStateException("Native dispenser API changed",error);}
        Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){agent=ByteBuddyAgent.install();}instrumentation=agent;
        AtomicReference<Throwable> failure=new AtomicReference<>();AtomicBoolean applied=new AtomicBoolean();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){
                @Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}
                @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.set(true);}
            }).type(named("net.minecraft.core.dispenser.DefaultDispenseItemBehavior"))
            .transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Dispense.class).on(named("dispense").and(takesArguments(2)))))
            .installOn(instrumentation);
        if(failure.get()!=null||!applied.get()){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native lantern dispenser hook not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native lantern dispenser reset rejected");}
    public static final class Dispense {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Object enter(@Advice.Argument(0) Object source,@Advice.Argument(1) Object stack){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictLanternDispense");if(callback instanceof BiFunction dispense)return dispense.apply(source,stack);}return null;
        }
        @Advice.OnMethodExit public static void exit(@Advice.Enter Object replacement,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result){if(replacement!=null)result=replacement;}
    }
}
