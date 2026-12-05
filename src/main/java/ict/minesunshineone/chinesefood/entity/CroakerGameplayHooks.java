package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.annotation.*;
import java.lang.instrument.Instrumentation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

final class CroakerGameplayHooks implements AutoCloseable {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.PARAMETER) public @interface Owner{}
    private final Instrumentation agent;private final net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer transformer;
    CroakerGameplayHooks(String owner){
        try{var fish=Class.forName("net.minecraft.world.entity.animal.fish.AbstractSchoolingFish");var goal=Class.forName("net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal");goal.getDeclaredField("mob");goal.getDeclaredMethod("canUse");goal.getDeclaredMethod("canContinueToUse");goal.getDeclaredMethod("lambda$canUse$0",fish);Class.forName("net.minecraft.world.entity.Mob").getDeclaredMethod("getPickResult");}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native fish gameplay signatures changed",error);}
        Instrumentation value;try{value=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){value=ByteBuddyAgent.install();}agent=value;var failure=new AtomicReference<Throwable>();Set<String> applied=ConcurrentHashMap.newKeySet();var targets=Set.of("net.minecraft.world.entity.Mob","net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal");
        transformer=new AgentBuilder.Default(new net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy().ignore(none())).disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.add(type.getName());}})
            .type(namedOneOf(targets.toArray(String[]::new))).transform((builder,type,loader,module,domain)->type.getName().endsWith("Mob")
                ?builder.visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Pick.class).on(named("getPickResult").and(takesArguments(0))))
                :builder.visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Scope.class).on(named("canUse").and(takesArguments(0))))
                    .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Candidate.class).on(named("lambda$canUse$0").and(takesArguments(1))))
                    .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Continue.class).on(named("canContinueToUse").and(takesArguments(0))))).installOn(agent);
        if(failure.get()!=null||!applied.containsAll(targets)){transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native croaker gameplay hooks not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Croaker gameplay hook reset rejected");}
    public static final class Pick{
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.This Object actor,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result,@Owner String owner){if(!actor.getClass().getName().equals("net.minecraft.world.entity.animal.fish.Cod"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerPick");if(callback instanceof Function pick){Object value=pick.apply(actor);if(value!=null)result=value;}}}
    }
    public static final class Scope{
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static AutoCloseable enter(@Advice.FieldValue("mob") Object actor,@Owner String owner){if(!actor.getClass().getName().equals("net.minecraft.world.entity.animal.fish.Cod"))return null;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSchoolScope");if(callback instanceof Function scope)return (AutoCloseable)scope.apply(actor);}return null;}
        @Advice.OnMethodExit(onThrowable=Throwable.class) public static void exit(@Advice.Enter AutoCloseable scope)throws Exception{if(scope!=null)scope.close();}
    }
    public static final class Candidate{
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.Argument(0) Object candidate,@Advice.Return(readOnly=false) boolean result,@Owner String owner){if(!result)return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSchoolCandidate");if(callback instanceof Predicate predicate)result=predicate.test(candidate);}}
    }
    public static final class Continue{
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.FieldValue("mob") Object actor,@Advice.Return(readOnly=false) boolean result,@Owner String owner){if(!result||!actor.getClass().getName().equals("net.minecraft.world.entity.animal.fish.Cod"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSchoolLeader");if(callback instanceof Predicate predicate)result=predicate.test(actor);}}
    }
}
