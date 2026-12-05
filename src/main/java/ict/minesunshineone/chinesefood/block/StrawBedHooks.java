package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

public final class StrawBedHooks implements AutoCloseable {
    private final Instrumentation instrumentation;private final ResettableClassFileTransformer transformer;
    public StrawBedHooks(){
        try{Class.forName("net.minecraft.world.entity.LivingEntity");Class.forName("net.minecraft.world.entity.player.Player");}catch(ClassNotFoundException error){throw new IllegalStateException(error);}
        Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){agent=ByteBuddyAgent.install();}instrumentation=agent;
        AtomicReference<Throwable> failure=new AtomicReference<>();AtomicInteger applied=new AtomicInteger();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION).with(new AgentBuilder.Listener.Adapter(){
            @Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}
            @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.incrementAndGet();}
        }).type(named("net.minecraft.world.entity.LivingEntity"))
            .transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Start.class).on(named("startSleeping").or(named("setPosToBed")).and(takesArguments(1)))).visit(Advice.to(Facing.class).on(named("getBedOrientation").and(takesArguments(0)))).visit(Advice.to(Exists.class).on(named("checkBedExists").and(takesArguments(0)))))
            .type(named("net.minecraft.world.entity.player.Player"))
            .transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Tick.class).on(named("tick").and(takesArguments(0)))))
            .installOn(instrumentation);
        if(failure.get()!=null||applied.get()<2){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native straw-bed hooks not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native straw-bed reset rejected");}
    public static final class Start {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Boolean enter(@Advice.This Object raw,@Advice.Argument(0) Object pos,@Advice.Origin("#m") String method){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply(method.equals("startSleeping")?"ictStrawBedStart":"ictStrawBedPosition");if(callback instanceof BiFunction start)return (Boolean)start.apply(raw,pos);}return null;
        }
        @Advice.OnMethodExit public static void exit(@Advice.Enter Boolean result,@Advice.Return(readOnly=false) boolean returned){if(result!=null)returned=result;}
    }
    public static final class Exists {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Boolean enter(@Advice.This Object raw){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictStrawBedValid");if(callback instanceof Function valid)return (Boolean)valid.apply(raw);}return null;
        }
        @Advice.OnMethodExit public static void exit(@Advice.Enter Boolean result,@Advice.Return(readOnly=false) boolean returned){if(result!=null)returned=result;}
    }
    public static final class Facing {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Object enter(@Advice.This Object raw){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictStrawBedFacing");if(callback instanceof Function facing)return facing.apply(raw);}return null;
        }
        @Advice.OnMethodExit public static void exit(@Advice.Enter Object result,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object returned){if(result!=null)returned=result;}
    }
    public static final class Tick {
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.This Object raw,@Advice.FieldValue("sleepCounter") int sleepCounter){
            if(sleepCounter==0)return;
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictStrawBedTick");if(callback instanceof Consumer tick)tick.accept(raw);}
        }
    }
}
