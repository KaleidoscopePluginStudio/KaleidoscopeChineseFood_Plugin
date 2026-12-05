package ict.minesunshineone.chinesefood.recipe;

import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Villager;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/** Only the outbound native trade list gets canonical CE rendering data. Never edits the merchant's offers. */
final class ChefTradePreview {
    private final Class<?> merchantMenu,nativeVillager;
    private final Field activeMenu, menuId, tradeInventory, merchant, firstCost;
    private final Method menuOffers, copyOffer, currentCost, secondCost, displayedCost, stackCount, costHolder, costCount, holderValue, stackItem, components, allOf;
    private final Constructor<?> offers, itemCost;

    ChefTradePreview() {
        try {
            var player=Class.forName("net.minecraft.server.level.ServerPlayer");
            merchantMenu=Class.forName("net.minecraft.world.inventory.MerchantMenu");
            nativeVillager=Class.forName("net.minecraft.world.entity.npc.villager.Villager");
            var merchantContainer=Class.forName("net.minecraft.world.inventory.MerchantContainer");
            activeMenu=player.getField("containerMenu");
            menuId=merchantMenu.getField("containerId");
            tradeInventory=merchantMenu.getDeclaredField("tradeContainer");tradeInventory.setAccessible(true);
            merchant=merchantContainer.getDeclaredField("merchant");merchant.setAccessible(true);
            menuOffers=merchantMenu.getMethod("getOffers");
            var offer=Class.forName("net.minecraft.world.item.trading.MerchantOffer");
            firstCost=offer.getField("baseCostA");copyOffer=offer.getMethod("copy");
            currentCost=offer.getMethod("getItemCostA");secondCost=offer.getMethod("getItemCostB");displayedCost=offer.getMethod("getCostA");
            var holder=Class.forName("net.minecraft.core.Holder");holderValue=holder.getMethod("value");
            var nativeCost=Class.forName("net.minecraft.world.item.trading.ItemCost");
            costHolder=nativeCost.getMethod("item");costCount=nativeCost.getMethod("count");
            var stack=Class.forName("net.minecraft.world.item.ItemStack");stackItem=stack.getMethod("getItem");stackCount=stack.getMethod("getCount");components=stack.getMethod("getComponents");
            var predicate=Class.forName("net.minecraft.core.component.DataComponentExactPredicate");
            allOf=predicate.getMethod("allOf",Class.forName("net.minecraft.core.component.DataComponentMap"));
            offers=Class.forName("net.minecraft.world.item.trading.MerchantOffers").getConstructor();
            player.getMethod("sendMerchantOffers",int.class,offers.getDeclaringClass(),int.class,int.class,boolean.class,boolean.class);
            itemCost=nativeCost.getConstructor(holder,int.class,predicate);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native Chef preview bindings changed",error);
        }
    }

    Object project(Object player,int containerId,Object authoritative,BiFunction<Villager,Object,Item> ingredient) {
        try {
            var actor=EntityProxy.INSTANCE.getBukkitEntity(player);
            if(actor==null || !Bukkit.isOwnedByCurrentRegion(actor))return authoritative;
            Object menu=activeMenu.get(player);
            if(menu==null||menu.getClass()!=merchantMenu||menuId.getInt(menu)!=containerId||menuOffers.invoke(menu)!=authoritative)
                return authoritative;
            Object rawMerchant=merchant.get(tradeInventory.get(menu));
            if(!nativeVillager.isInstance(rawMerchant))return authoritative;
            if(!(EntityProxy.INSTANCE.getBukkitEntity(rawMerchant) instanceof Villager chef)||!Bukkit.isOwnedByCurrentRegion(chef))
                return authoritative;
            List<?> existing=(List<?>)authoritative;
            if(existing.isEmpty()||existing.size()>64)return authoritative;
            var projected=new ArrayList<Object>(existing.size());boolean changed=false;
            for(Object offer:existing){
                Item item=ingredient.apply(chef,offer);
                Object next=item==null?offer:withCanonicalCost(offer,item);
                projected.add(next);changed|=next!=offer;
            }
            if(!changed)return authoritative;
            @SuppressWarnings("unchecked") var packetOffers=(List<Object>)offers.newInstance();
            packetOffers.addAll(projected);
            return packetOffers;
        }catch(ReflectiveOperationException error){
            throw new IllegalStateException("Cannot project native Chef offers",error);
        }
    }

    Object withCanonicalCost(Object offer,Item ingredient)throws ReflectiveOperationException {
        if(ingredient.isEmpty() || ingredient.getDefinitionOrNull()==null || ((Optional<?>)secondCost.invoke(offer)).isPresent())return offer;
        Object current=currentCost.invoke(offer),holder=costHolder.invoke(current);
        Object canonical=ingredient.minecraftItem();
        if(holderValue.invoke(holder)!=stackItem.invoke(canonical))return offer;
        // ItemCost streams only holder, count and component predicate, not the cached display stack.
        // Supply the canonical CE components to the packet copy so CE's normal merchant remap
        // sees the same input as its inventory remap, rather than the carrier's defaults.
        Object cost=itemCost.newInstance(holder,costCount.invoke(current),allOf.invoke(null,components.invoke(canonical)));
        Object detached=copyOffer.invoke(offer);
        firstCost.set(detached,cost);
        // A canonical item can have a lower stack cap than the original carrier. The client must
        // not advertise a cheaper quote if a high demand would hit only the projected cap.
        return stackCount.invoke(displayedCost.invoke(offer)).equals(stackCount.invoke(displayedCost.invoke(detached)))?detached:offer;
    }
}
