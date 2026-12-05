package ict.minesunshineone.chinesefood.recipe;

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

/** Changes only a real chef's candidate pool, leaving native selection, stock and XP handling intact. */
final class ChefTradeHooks implements AutoCloseable {
    private final Instrumentation agent;private final ResettableClassFileTransformer transformer;
    ChefTradeHooks(){
        try{var npc=Class.forName("net.minecraft.world.entity.npc.villager.AbstractVillager");for(String method:List.of("addOffersFromItemListings","addOffersFromItemListingsWithoutDuplicates"))npc.getDeclaredMethod(method,Class.forName("net.minecraft.world.level.storage.loot.LootContext"),Class.forName("net.minecraft.world.item.trading.MerchantOffers"),Class.forName("net.minecraft.core.HolderSet"),int.class,npc);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native chef trade selection changed",error);}
        try{
            var nativeChef=Class.forName("net.minecraft.world.entity.npc.villager.Villager");
            nativeChef.getDeclaredMethod("updateSpecialPrices",Class.forName("net.minecraft.world.entity.player.Player"));
            nativeChef.getDeclaredMethod("rewardTradeXp",Class.forName("net.minecraft.world.item.trading.MerchantOffer"));
            nativeChef.getDeclaredMethod("customServerAiStep",Class.forName("net.minecraft.server.level.ServerLevel"),boolean.class);
        }
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native chef pricing or promotion changed",error);}
        Instrumentation current;try{current=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){current=ByteBuddyAgent.install();}agent=current;
        Set<String> targets=Set.of("net.minecraft.world.entity.npc.villager.Villager","net.minecraft.world.entity.npc.villager.AbstractVillager","net.minecraft.world.item.trading.VillagerTrade","net.minecraft.world.item.trading.MerchantOffer","net.minecraft.server.level.ServerPlayer"),applied=ConcurrentHashMap.newKeySet();AtomicReference<Throwable> failure=new AtomicReference<>();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.add(type.getName());}})
            .type(namedOneOf(targets.toArray(String[]::new))).transform((builder,type,loader,module,domain)->{
                if(type.getName().endsWith(".AbstractVillager"))return builder.visit(Advice.to(Pool.class).on(namedOneOf("addOffersFromItemListings","addOffersFromItemListingsWithoutDuplicates").and(isStatic()).and(takesArguments(5))));
                if(type.getName().endsWith(".Villager"))return ChefCareerWeave.apply(builder
                        .visit(Advice.to(RestockPrice.class).on(named("updateSpecialPrices").and(takesArguments(1)).and(returns(void.class))))
                        .visit(Advice.to(CareerTick.class).on(named("customServerAiStep").and(takesArguments(2)).and(takesArgument(1,boolean.class)))));
                if(type.getName().endsWith(".VillagerTrade"))return builder.visit(Advice.to(Offer.class).on(named("getOffer").and(takesArguments(1))));
                if(type.getName().endsWith(".ServerPlayer"))return builder.visit(Advice.to(Preview.class).on(named("sendMerchantOffers").and(takesArguments(6))));
                return builder.visit(Advice.to(Cost.class).on(named("satisfiedBy").and(takesArguments(2))));
            }).installOn(agent);
        if(failure.get()!=null||!applied.containsAll(targets)){transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native chef trade hooks failed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(agent,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Chef trade hook reset rejected");}
    public static final class CareerTick {
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"})
        public static void exit(@Advice.This Object villager,@Advice.Argument(0) Object level,@Advice.Argument(1) boolean inactive,
                                @Advice.FieldValue("villagerXp") int xp){
            if(inactive||xp<10)return;
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter
                    &&getter.apply("ictChefCareerTick") instanceof BiConsumer callback)callback.accept(villager,level);
        }
    }
    public static final class RestockPrice {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes","unchecked"})
        public static boolean enter(@Advice.This Object villager,@Advice.Argument(0) Object trader){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter
                    &&getter.apply("ictChefRestockPrice") instanceof BiPredicate callback)return callback.test(villager,trader);
            return false;
        }
    }
    public static final class Pool {
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static void enter(@Advice.Argument(value=2,readOnly=false,typing=Assigner.Typing.DYNAMIC) Object pool,@Advice.Argument(4) Object npc){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefPool");if(callback instanceof BiFunction function)pool=function.apply(npc,pool);}}
    }
    public static final class Offer {
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.This Object trade,@Advice.Argument(0) Object context,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object offer){if(offer==null)return;var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefOffer");if(callback instanceof BiFunction function)offer=function.apply(trade,new Object[]{offer,context});}}
    }
    public static final class Preview {
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static void enter(@Advice.This Object actor,@Advice.Argument(0) int menuId,
                @Advice.Argument(value=1,readOnly=false,typing=Assigner.Typing.DYNAMIC) Object offers){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefPreview");if(callback instanceof BiFunction function)offers=function.apply(actor,new Object[]{menuId,offers});}
        }
    }
    public static final class Cost {
        @Advice.OnMethodEnter(skipOn=Advice.OnNonDefaultValue.class) @SuppressWarnings({"rawtypes","unchecked"}) public static Boolean enter(@Advice.This Object offer,@Advice.Argument(0) Object first,@Advice.Argument(1) Object second){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictChefCost");if(callback instanceof BiFunction function)return (Boolean)function.apply(offer,new Object[]{first,second});}return null;}
        @Advice.OnMethodExit public static void exit(@Advice.Enter Boolean ours,@Advice.Return(readOnly=false) boolean result){if(ours!=null)result=ours;}
    }
}
