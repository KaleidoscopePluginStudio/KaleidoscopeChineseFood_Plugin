package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.annotation.*;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

final class CroakerSpawnHooks implements AutoCloseable {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.PARAMETER) public @interface Owner{}
    private final Instrumentation agent;private final net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer transformer;
    CroakerSpawnHooks(String owner){
        try{
            var spawner=Class.forName("net.minecraft.world.level.NaturalSpawner");var category=Class.forName("net.minecraft.world.entity.MobCategory");var level=Class.forName("net.minecraft.server.level.ServerLevel");var pos=Class.forName("net.minecraft.core.BlockPos");var structure=Class.forName("net.minecraft.world.level.StructureManager");var generator=Class.forName("net.minecraft.world.level.chunk.ChunkGenerator");
            spawner.getDeclaredMethod("mobsAt",level,structure,generator,category,pos);
            spawner.getDeclaredMethod("spawnCategoryForPosition",category,level,Class.forName("net.minecraft.world.level.chunk.ChunkAccess"),pos,Class.forName("net.minecraft.world.level.NaturalSpawner$SpawnPredicate"),Class.forName("net.minecraft.world.level.NaturalSpawner$AfterSpawnCallback"),int.class,Consumer.class);
            spawner.getDeclaredMethod("isValidSpawnPostitionForType",level,category,structure,generator,Class.forName("net.minecraft.world.level.biome.MobSpawnSettings$SpawnerData"),Class.forName("net.minecraft.core.BlockPos$MutableBlockPos"),double.class);
            spawner.getDeclaredMethod("getMobForSpawn",level,Class.forName("net.minecraft.world.entity.EntityType"));
            spawner.getDeclaredMethod("canSpawnMobAt",level,structure,generator,category,Class.forName("net.minecraft.world.level.biome.MobSpawnSettings$SpawnerData"),pos);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native croaker spawn signatures changed",error);}
        Instrumentation value;try{value=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){value=ByteBuddyAgent.install();}agent=value;var failure=new AtomicReference<Throwable>();var applied=new AtomicBoolean();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.set(true);}})
            .type(named("net.minecraft.world.level.NaturalSpawner")).transform((builder,type,loader,module,domain)->builder
                .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Pool.class).on(named("mobsAt").and(takesArguments(5))))
                .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Scope.class).on(named("spawnCategoryForPosition").and(takesArguments(8))))
                .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Select.class).on(named("isValidSpawnPostitionForType").and(takesArguments(7))))
                .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Membership.class).on(named("canSpawnMobAt").and(takesArguments(6))))
                .visit(Advice.withCustomMapping().bind(Owner.class,owner).to(Create.class).on(named("getMobForSpawn").and(takesArguments(2))))).installOn(agent);
        if(failure.get()!=null||!applied.get()){transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native croaker spawn hooks not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Croaker spawn hook reset rejected");}
    public static final class Pool{
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.Argument(0) Object level,@Advice.Argument(3) Object category,@Advice.Argument(4) Object pos,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result,@Owner String owner){if(!((Enum<?>)category).name().equals("WATER_AMBIENT"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSpawnPool");if(callback instanceof Function pool)result=pool.apply(new Object[]{level,pos,result});}}
    }
    public static final class Scope{
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static AutoCloseable enter(@Advice.Argument(0) Object category,@Owner String owner){if(!((Enum<?>)category).name().equals("WATER_AMBIENT"))return null;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSpawnScope");if(callback instanceof Supplier scope)return (AutoCloseable)scope.get();}return null;}
        @Advice.OnMethodExit(onThrowable=Throwable.class) public static void exit(@Advice.Enter AutoCloseable scope)throws Exception{if(scope!=null)scope.close();}
    }
    public static final class Select{
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static void enter(@Advice.Argument(1) Object category,@Advice.Argument(4) Object entry,@Owner String owner){if(!((Enum<?>)category).name().equals("WATER_AMBIENT"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSpawnSelect");if(callback instanceof Consumer select)select.accept(entry);}}
    }
    public static final class Create{
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.Return Object mob,@Owner String owner){if(mob==null||!mob.getClass().getName().equals("net.minecraft.world.entity.animal.fish.Cod"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSpawnCreate");if(callback instanceof Consumer create)create.accept(mob);}}
    }
    public static final class Membership{
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.Argument(0) Object level,@Advice.Argument(3) Object category,@Advice.Argument(4) Object entry,@Advice.Argument(5) Object pos,@Advice.Return(readOnly=false) boolean result,@Owner String owner){if(!result||!((Enum<?>)category).name().equals("WATER_AMBIENT"))return;var plugin=Bukkit.getPluginManager().getPlugin(owner);if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){var callback=getter.apply("ictCroakerSpawnMembership");if(callback instanceof Predicate check)result=check.test(new Object[]{entry,level,pos});}}
    }
}
