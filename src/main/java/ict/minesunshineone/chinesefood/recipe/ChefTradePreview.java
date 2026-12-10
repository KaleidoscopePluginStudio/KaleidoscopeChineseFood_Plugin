package ict.minesunshineone.chinesefood.recipe;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.momirealms.craftengine.core.item.Item;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/** Only the outbound native trade list gets canonical CE rendering data. Never edits the merchant's offers. */
final class ChefTradePreview {
    private final Field tradeInventory;
    private final Field merchant;

    ChefTradePreview() {
        try {
            this.tradeInventory = MerchantMenu.class.getDeclaredField("tradeContainer");
            this.tradeInventory.setAccessible(true);
            this.merchant = MerchantContainer.class.getDeclaredField("merchant");
            this.merchant.setAccessible(true);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native Chef preview bindings changed", error);
        }
    }

    Object project(Object rawPlayer, int containerId, Object authoritative, BiFunction<Villager, Object, Item> ingredient) {
        try {
            ServerPlayer player = (ServerPlayer) rawPlayer;
            Entity actor = player.getBukkitEntity();
            if (actor == null || !Bukkit.isOwnedByCurrentRegion(actor)) {
                return authoritative;
            }
            if (!(player.containerMenu instanceof MerchantMenu menu) || menu.getClass() != MerchantMenu.class
                    || menu.containerId != containerId || menu.getOffers() != authoritative) {
                return authoritative;
            }
            Object rawMerchant = this.merchant.get(this.tradeInventory.get(menu));
            if (!(rawMerchant instanceof net.minecraft.world.entity.npc.villager.Villager nativeChef)) {
                return authoritative;
            }
            if (!(nativeChef.getBukkitEntity() instanceof Villager chef) || !Bukkit.isOwnedByCurrentRegion(chef)) {
                return authoritative;
            }
            MerchantOffers existing = (MerchantOffers) authoritative;
            if (existing.isEmpty() || existing.size() > 64) {
                return authoritative;
            }
            List<MerchantOffer> projected = new ArrayList<>(existing.size());
            boolean changed = false;
            for (MerchantOffer offer : existing) {
                Item item = ingredient.apply(chef, offer);
                MerchantOffer next = item == null ? offer : withCanonicalCost(offer, item);
                projected.add(next);
                changed |= next != offer;
            }
            if (!changed) {
                return authoritative;
            }
            MerchantOffers packetOffers = new MerchantOffers();
            packetOffers.addAll(projected);
            return packetOffers;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot project native Chef offers", error);
        }
    }

    MerchantOffer withCanonicalCost(MerchantOffer offer, Item ingredient) {
        if (ingredient.isEmpty() || ingredient.getDefinitionOrNull() == null || offer.getItemCostB().isPresent()) {
            return offer;
        }
        ItemCost current = offer.getItemCostA();
        Holder<net.minecraft.world.item.Item> holder = current.item();
        ItemStack canonical = (ItemStack) ingredient.minecraftItem();
        if (holder.value() != canonical.getItem()) {
            return offer;
        }
        // ItemCost streams only holder, count and component predicate, not the cached display stack.
        // Supply the canonical CE components to the packet copy so CE's normal merchant remap
        // sees the same input as its inventory remap, rather than the carrier's defaults.
        ItemCost cost = new ItemCost(holder, current.count(), DataComponentExactPredicate.allOf(canonical.getComponents()));
        MerchantOffer detached = offer.copy();
        detached.baseCostA = cost;
        // A canonical item can have a lower stack cap than the original carrier. The client must
        // not advertise a cheaper quote if a high demand would hit only the projected cap.
        return offer.getCostA().getCount() == detached.getCostA().getCount() ? detached : offer;
    }
}
