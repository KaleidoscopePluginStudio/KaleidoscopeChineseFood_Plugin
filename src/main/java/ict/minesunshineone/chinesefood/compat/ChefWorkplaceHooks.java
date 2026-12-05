package ict.minesunshineone.chinesefood.compat;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

final class ChefWorkplaceHooks implements AutoCloseable {
    private final Instrumentation agent;private final ResettableClassFileTransformer transformer;
    ChefWorkplaceHooks(){Set<String> targets=Set.of("net.minecraft.world.entity.ai.village.poi.PoiTypes","net.minecraft.world.entity.ai.village.poi.PoiType");try{var state=Class.forName("net.minecraft.world.level.block.state.BlockState");var types=Class.forName("net.minecraft.world.entity.ai.village.poi.PoiTypes");types.getDeclaredMethod("forState",state);types.getDeclaredMethod("hasPoi",state);var poi=Class.forName("net.minecraft.world.entity.ai.village.poi.PoiType");poi.getDeclaredMethod("is",state);poi.getDeclaredMethod("matchingStates");}catch(ReflectiveOperationException error){throw new IllegalStateException("Native Chef POI signatures changed",error);}
        Instrumentation current;try{current=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){current=ByteBuddyAgent.install();}agent=current;var applied=ConcurrentHashMap.<String>newKeySet();var failure=new AtomicReference<Throwable>();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.add(type.getName());}})
                .type(namedOneOf(targets.toArray(String[]::new))).transform((builder,type,loader,module,domain)->type.getName().endsWith(".PoiTypes")?builder.visit(Advice.to(ForState.class).on(named("forState").and(takesArguments(1)))).visit(Advice.to(Has.class).on(named("hasPoi").and(takesArguments(1)))):builder.visit(Advice.to(Matches.class).on(named("is").and(takesArguments(1)))).visit(Advice.to(States.class).on(named("matchingStates").and(takesArguments(0))))).installOn(agent);
        if(failure.get()!=null||!applied.containsAll(targets)){transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Chef native POI hooks failed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Chef POI hook reset rejected");}
    public static final class ForState {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Object enter(@Advice.Argument(0) Object state){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefPoiType");if(callback instanceof Function function)return function.apply(state);}return null;}
        @Advice.OnMethodExit public static void exit(@Advice.Enter Object mapped,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result){if(mapped!=null)result=mapped;}
    }
    public static final class Has {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Boolean enter(@Advice.Argument(0) Object state){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefPoiHas");if(callback instanceof Function function)return (Boolean)function.apply(state);}return null;}
        @Advice.OnMethodExit public static void exit(@Advice.Enter Boolean mapped,@Advice.Return(readOnly=false) boolean result){if(mapped!=null)result=mapped;}
    }
    public static final class Matches {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Boolean enter(@Advice.This Object type,@Advice.Argument(0) Object state){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefPoiMatches");if(callback instanceof BiFunction function)return (Boolean)function.apply(type,state);}return null;}
        @Advice.OnMethodExit public static void exit(@Advice.Enter Boolean mapped,@Advice.Return(readOnly=false) boolean result){if(mapped!=null)result=mapped;}
    }
    public static final class States {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Object enter(@Advice.This Object type){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefPoiStates");if(callback instanceof Function function)return function.apply(type);}return null;}
        @Advice.OnMethodExit public static void exit(@Advice.Enter Object mapped,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result){if(mapped!=null)result=mapped;}
    }
}
