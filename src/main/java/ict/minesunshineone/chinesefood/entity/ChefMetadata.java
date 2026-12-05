package ict.minesunshineone.chinesefood.entity;

import ict.minesunshineone.chinesefood.bootstrap.ChefRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.invoke.*;
import java.lang.instrument.Instrumentation;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Registry entries live for the JVM; keep their vanilla-client wire translation for the same lifetime. */
public final class ChefMetadata {
    private final MethodHandle metaValue,metaId,serializer,withProfession,profession,holderValue,constructor,encode;
    private final Class<?> villagerData;
    private final Object chef,butcher;
    public final BiPredicate<Object,Object> callback=this::write;
    private final Instrumentation agent;private final ResettableClassFileTransformer transformer;
    public ChefMetadata(){try{
        ChefRegistry.loadExisting();var lookup=MethodHandles.publicLookup();var holder=Class.forName("net.minecraft.core.Holder");holderValue=lookup.findVirtual(holder,"value",MethodType.methodType(Object.class));chef=holderValue.invoke(ChefRegistry.chef);
        var registry=Class.forName("net.minecraft.core.Registry");var identifier=Class.forName("net.minecraft.resources.Identifier");Object professions=Class.forName("net.minecraft.core.registries.BuiltInRegistries").getField("VILLAGER_PROFESSION").get(null);Object key=((Optional<?>)registry.getMethod("getResourceKey",Object.class).invoke(professions,registry.getMethod("getValue",identifier).invoke(professions,identifier.getMethod("parse",String.class).invoke(null,"minecraft:butcher")))).orElseThrow();butcher=registry.getMethod("getOrThrow",Class.forName("net.minecraft.resources.ResourceKey")).invoke(professions,key);
        villagerData=Class.forName("net.minecraft.world.entity.npc.villager.VillagerData");profession=lookup.findVirtual(villagerData,"profession",MethodType.methodType(holder));withProfession=lookup.findVirtual(villagerData,"withProfession",MethodType.methodType(villagerData,holder));
        var value=Class.forName("net.minecraft.network.syncher.SynchedEntityData$DataValue");var dataType=Class.forName("net.minecraft.network.syncher.EntityDataSerializer");var buffer=Class.forName("net.minecraft.network.RegistryFriendlyByteBuf");
        metaValue=lookup.findVirtual(value,"value",MethodType.methodType(Object.class));metaId=lookup.findVirtual(value,"id",MethodType.methodType(int.class));serializer=lookup.findVirtual(value,"serializer",MethodType.methodType(dataType));constructor=lookup.findConstructor(value,MethodType.methodType(void.class,int.class,dataType,Object.class));encode=lookup.findVirtual(value,"write",MethodType.methodType(void.class,buffer));
    }catch(Throwable error){throw new IllegalStateException("Chef client metadata bindings changed",error);}
        Instrumentation current;try{current=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){current=ByteBuddyAgent.install();}agent=current;var failure=new AtomicReference<Throwable>();var applied=new AtomicBoolean();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.set(true);}})
                .type(named("net.minecraft.network.syncher.SynchedEntityData$DataValue")).transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Wire.class).on(named("write").and(takesArguments(1))))).installOn(agent);
        if(failure.get()!=null||!applied.get()){transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Chef client metadata hook failed",failure.get());}
    }
    private boolean write(Object item,Object buffer){try{
        Object value=metaValue.invoke(item);if(!villagerData.isInstance(value)||holderValue.invoke(profession.invoke(value))!=chef)return false;
        Object mapped=withProfession.invoke(value,butcher);Object replacement=constructor.invoke((int)metaId.invoke(item),serializer.invoke(item),mapped);encode.invoke(replacement,buffer);return true;
    }catch(Throwable error){throw new IllegalStateException("Cannot encode vanilla-safe Chef metadata",error);}}
    public static final class Wire {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static boolean enter(@Advice.This Object item,@Advice.FieldValue("value") Object value,@Advice.Argument(0) Object buffer){if(value==null||!value.getClass().getName().equals("net.minecraft.world.entity.npc.villager.VillagerData"))return false;var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin instanceof Function getter){Object callback=getter.apply("ictChefMetadata");if(callback instanceof BiPredicate mapper)return mapper.test(item,buffer);}return false;}
    }
}
