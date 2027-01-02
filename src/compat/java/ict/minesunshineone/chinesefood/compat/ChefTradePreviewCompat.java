package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.proxy.minecraft.core.component.DataComponentExactPredicateProxy;
import net.momirealms.craftengine.proxy.minecraft.world.item.trading.ItemCostProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Villager;

/** Only the outbound native trade list gets canonical CE rendering data. Never edits the merchant's offers. */
final class ChefTradePreviewCompat {
    private static final MethodHandle LEGACY_ALL_OF = resolveLegacyAllOf();

    private static MethodHandle resolveLegacyAllOf() {
        if (DataComponentExactPredicateProxy.INSTANCE != null) {
            return null;
        }
        try {
            Class<?> predicateClass = Class.forName("net.minecraft.core.component.DataComponentPredicate");
            for (Method method : predicateClass.getMethods()) {
                if ("allOf".equals(method.getName()) && method.getParameterCount() == 1) {
                    return MethodHandles.publicLookup().unreflect(method)
                            .asType(MethodType.methodType(Object.class, Object.class));
                }
            }
            throw new IllegalStateException("No component predicate allOf method found");
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private final Field tradeInventory;
    private final Field merchant;
    private final Field baseCostA;

    ChefTradePreviewCompat() {
        try {
            this.tradeInventory = MerchantMenu.class.getDeclaredField("tradeContainer");
            this.tradeInventory.setAccessible(true);
            this.merchant = MerchantContainer.class.getDeclaredField("merchant");
            this.merchant.setAccessible(true);
            this.baseCostA = MerchantOffer.class.getDeclaredField("baseCostA");
            this.baseCostA.setAccessible(true);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native Chef preview bindings changed", error);
        }
    }

    Object project(Object rawPlayer, int containerId, Object authoritative, BiFunction<Villager, Object, Item> ingredient) {
        try {
            ServerPlayer player = (ServerPlayer) rawPlayer;
            org.bukkit.entity.Entity actor = player.getBukkitEntity();
            if (actor == null || !Bukkit.isOwnedByCurrentRegion(actor)) {
                return authoritative;
            }
            if (!(player.containerMenu instanceof MerchantMenu menu) || menu.getClass() != MerchantMenu.class
                    || menu.containerId != containerId || menu.getOffers() != authoritative) {
                return authoritative;
            }
            Object rawMerchant = this.merchant.get(this.tradeInventory.get(menu));
            if (!VillagerDataCompat.isVillager(rawMerchant) || !(rawMerchant instanceof Entity nativeEntity)) {
                return authoritative;
            }
            if (!(nativeEntity.getBukkitEntity() instanceof Villager chef) || !Bukkit.isOwnedByCurrentRegion(chef)) {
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

    MerchantOffer withCanonicalCost(MerchantOffer offer, Item ingredient) throws ReflectiveOperationException {
        if (ingredient.isEmpty() || ingredient.getDefinitionOrNull() == null || offer.getItemCostB().isPresent()) {
            return offer;
        }
        ItemCost current = offer.getItemCostA();
        Holder<net.minecraft.world.item.Item> holder = current.item();
        ItemStack canonical = (ItemStack) ingredient.minecraftItem();
        if (holder.value() != canonical.getItem()) {
            return offer;
        }
        Object predicate = allOfComponents(canonical);
        ItemCost cost = (ItemCost) ItemCostProxy.INSTANCE.newInstance(holder, current.count(), predicate);
        MerchantOffer detached = offer.copy();
        this.baseCostA.set(detached, cost);
        return offer.getCostA().getCount() == detached.getCostA().getCount() ? detached : offer;
    }

    private static Object allOfComponents(ItemStack canonical) {
        if (DataComponentExactPredicateProxy.INSTANCE != null) {
            return DataComponentExactPredicateProxy.INSTANCE.allOf(canonical.getComponents());
        }
        try {
            return LEGACY_ALL_OF.invokeExact((Object) canonical.getComponents());
        } catch (Throwable error) {
            if (error instanceof Error err) throw err;
            throw new IllegalStateException("Cannot build component predicate", error);
        }
    }
}
