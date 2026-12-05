package ict.minesunshineone.chinesefood.recipe;

import net.momirealms.craftengine.core.item.Item;
import java.lang.reflect.*;
import java.util.*;
import java.util.stream.Stream;

/** Cached 26.3 bindings; CE still builds and identifies the real input/output stacks. */
final class ChefTradeNative {
    record Built(Object trade,Object costStack,Object resultStack){}
    private final Constructor<?> costConstructor,componentCost;
    private final Constructor<?> itemCost;
    private final Method item,holder,count,components,getComponent,predicate,template,tradeBuilder,tradeBuild,direct,holderDirect,stream,baseCost,defaultCost,result,maxUses,xp,multiplier,sameStack,stackCount,costStack,secondCost;
    private final Object customData;
    ChefTradeNative(){try{
        var stack=Class.forName("net.minecraft.world.item.ItemStack");var itemLike=Class.forName("net.minecraft.world.level.ItemLike");var type=Class.forName("net.minecraft.core.component.DataComponentType");var cost=Class.forName("net.minecraft.world.item.trading.TradeCost");var holderType=Class.forName("net.minecraft.core.Holder");var exact=Class.forName("net.minecraft.core.component.DataComponentExactPredicate");var result=Class.forName("net.minecraft.world.item.ItemStackTemplate");var trade=Class.forName("net.minecraft.world.item.trading.VillagerTrade");var builder=Class.forName("net.minecraft.world.item.trading.VillagerTrade$Builder");var set=Class.forName("net.minecraft.core.HolderSet");
        item=stack.getMethod("getItem");costConstructor=cost.getConstructor(itemLike,int.class);holder=cost.getMethod("item");count=cost.getMethod("count");components=cost.getMethod("components");componentCost=cost.getConstructor(holderType,holderType,exact);
        customData=Class.forName("net.minecraft.core.component.DataComponents").getField("CUSTOM_DATA").get(null);getComponent=stack.getMethod("get",type);predicate=exact.getMethod("expect",type,Object.class);template=result.getMethod("fromStack",stack);tradeBuilder=trade.getMethod("builder",cost,result,int.class,int.class,float.class);tradeBuild=builder.getMethod("build");direct=set.getMethod("direct",List.class);holderDirect=holderType.getMethod("direct",Object.class);stream=set.getMethod("stream");var offer=Class.forName("net.minecraft.world.item.trading.MerchantOffer");baseCost=offer.getMethod("getCostA");defaultCost=offer.getMethod("getBaseCostA");this.result=offer.getMethod("getResult");maxUses=offer.getMethod("getMaxUses");xp=offer.getMethod("getXp");multiplier=offer.getMethod("getPriceMultiplier");secondCost=offer.getMethod("getItemCostB");sameStack=stack.getMethod("isSameItemSameComponents",stack,stack);stackCount=stack.getMethod("getCount");var nativeCost=Class.forName("net.minecraft.world.item.trading.ItemCost");itemCost=nativeCost.getConstructor(holderType,int.class,exact);costStack=nativeCost.getMethod("itemStack");
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Native chef trade bindings changed",error);}}
    Built trade(Item input,Item output,int maxUses,int xp,float multiplier){try{
        Object stack=input.minecraftItem(),base=costConstructor.newInstance(item.invoke(stack),input.count());Object data=getComponent.invoke(stack,customData);Object required=data==null?components.invoke(base):predicate.invoke(null,customData,data);
        Object nativeCost=componentCost.newInstance(holder.invoke(base),count.invoke(base),required),outputStack=output.minecraftItem();Object built=tradeBuild.invoke(tradeBuilder.invoke(null,nativeCost,template.invoke(null,outputStack),maxUses,xp,multiplier));Object expected=costStack.invoke(itemCost.newInstance(holder.invoke(base),input.count(),required));return new Built(built,expected,outputStack);
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot build source chef trade",error);}}
    Object reference(Object value){try{return holderDirect.invoke(null,value);}catch(ReflectiveOperationException error){throw new IllegalStateException(error);}}
    List<Object> holders(Object set){try{return ((Stream<?>)stream.invoke(set)).map(value->(Object)value).toList();}catch(ReflectiveOperationException error){throw new IllegalStateException(error);}}
    Object set(List<Object> holders){try{return direct.invoke(null,holders);}catch(ReflectiveOperationException error){throw new IllegalStateException(error);}}
    int costCount(Object offer){try{return net.momirealms.craftengine.bukkit.util.ItemStackUtils.wrap(net.momirealms.craftengine.bukkit.util.ItemStackUtils.asCraftMirror(baseCost.invoke(offer))).count();}catch(ReflectiveOperationException error){throw new IllegalStateException(error);}}
    boolean profile(Object offer,Object expectedCost,Object expectedResult,int uses,int experience,float price){try{
        if((int)maxUses.invoke(offer)!=uses||(int)xp.invoke(offer)!=experience||Float.compare((float)multiplier.invoke(offer),price)!=0||!((Optional<?>)secondCost.invoke(offer)).isEmpty())return false;
        Object first=defaultCost.invoke(offer),output=result.invoke(offer);return stackCount.invoke(first).equals(stackCount.invoke(expectedCost))&&stackCount.invoke(output).equals(stackCount.invoke(expectedResult))&&(boolean)sameStack.invoke(null,first,expectedCost)&&(boolean)sameStack.invoke(null,output,expectedResult);
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot identify saved source offer",error);}}
}
