package ict.minesunshineone.chinesefood.item;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Snowball removes itself after cancelled block hits; marked firecrackers own that path. */
public final class FirecrackerHooks implements AutoCloseable {
    private final Instrumentation instrumentation;private final ResettableClassFileTransformer transformer;
    public FirecrackerHooks(){
        try{Class.forName("net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball");}catch(ClassNotFoundException error){throw new IllegalStateException("Native snowball API changed",error);}
        Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){agent=ByteBuddyAgent.install();}instrumentation=agent;
        AtomicReference<Throwable> failure=new AtomicReference<>();AtomicBoolean applied=new AtomicBoolean();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){
                @Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}
                @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.set(true);}
            }).type(named("net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball"))
            .transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Hit.class).on(named("onHit").and(takesArguments(1)))).visit(Advice.to(EntityHit.class).on(named("onHitEntity").and(takesArguments(1)))))
            .installOn(instrumentation);
        if(failure.get()!=null||!applied.get()){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native firecracker hit hook not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native firecracker reset rejected");}
    public static final class Hit {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static boolean enter(@Advice.This Object raw,@Advice.Argument(0) Object result){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictFirecrackerHit");if(callback instanceof BiPredicate hit)return hit.test(raw,result);}return false;
        }
    }
    public static final class EntityHit {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static boolean enter(@Advice.This Object raw){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictFirecrackerSkipEntityHit");if(callback instanceof Predicate hit)return hit.test(raw);}return false;
        }
    }
}
