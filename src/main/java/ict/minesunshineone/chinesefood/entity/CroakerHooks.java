package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.annotation.*;
import java.lang.instrument.Instrumentation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

final class CroakerHooks implements AutoCloseable {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.PARAMETER) public @interface Owner{}
    private final Instrumentation agent;private final net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer transformer;
    CroakerHooks(String owner){
        try{Class.forName("net.minecraft.world.entity.LivingEntity").getDeclaredMethod("tick");Class.forName("net.minecraft.world.entity.LivingEntity").getDeclaredMethod("inactiveTick");Class.forName("net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket").getDeclaredMethod("write",Class.forName("net.minecraft.network.RegistryFriendlyByteBuf"));Class.forName("net.minecraft.world.entity.animal.fish.Cod");}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native croaker display signatures changed",error);}
        Instrumentation value;try{value=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){value=ByteBuddyAgent.install();}agent=value;
        var failure=new AtomicReference<Throwable>();Set<String> applied=ConcurrentHashMap.newKeySet();var targets=Set.of("net.minecraft.world.entity.LivingEntity","net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket");
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.add(type.getName());}})
            .type(namedOneOf(targets.toArray(String[]::new))).transform((builder,type,loader,module,domain)->type.getName().endsWith("Packet")
                ?builder.visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Metadata.class).on(named("write").and(takesArguments(1))))
                :builder.visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Tick.class).on(namedOneOf("tick","inactiveTick").and(takesArguments(0))))).installOn(agent);
        if(failure.get()!=null||!applied.containsAll(targets)){transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native croaker display hooks not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Croaker hook reset rejected");}
    public static final class Tick {
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.This Object actor,@Owner String owner){if(!actor.getClass().getName().equals("net.minecraft.world.entity.animal.fish.Cod"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerTick");if(callback instanceof Consumer tick)tick.accept(actor);}}
    }
    public static final class Metadata {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static boolean enter(@Advice.This Object packet,@Advice.Argument(0) Object buffer,@Owner String owner){var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerMetadata");if(callback instanceof BiPredicate transform)return transform.test(packet,buffer);}return false;}
    }
}
