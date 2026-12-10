package ict.minesunshineone.chinesefood.recipe;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.TradeCost;
import net.minecraft.world.item.trading.VillagerTrade;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;

import java.util.List;

/** Direct 26.3 bindings; CE still builds and identifies the real input/output stacks. */
final class ChefTradeNative {
    record Built(Object trade, Object costStack, Object resultStack) { }

    Built trade(Item input, Item output, int maxUses, int xp, float multiplier) {
        ItemStack stack = (ItemStack) input.minecraftItem();
        TradeCost base = new TradeCost(stack.getItem(), input.count());
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        DataComponentExactPredicate required = data == null ? base.components() : DataComponentExactPredicate.expect(DataComponents.CUSTOM_DATA, data);
        TradeCost nativeCost = new TradeCost(base.item(), base.count(), required);
        ItemStack outputStack = (ItemStack) output.minecraftItem();
        VillagerTrade built = VillagerTrade.builder(nativeCost, ItemStackTemplate.fromStack(outputStack), maxUses, xp, multiplier).build();
        ItemStack expected = new ItemCost(base.item(), input.count(), required).itemStack();
        return new Built(built, expected, outputStack);
    }

    Object reference(Object value) {
        return Holder.direct(value);
    }

    @SuppressWarnings("unchecked")
    List<Object> holders(Object set) {
        return ((HolderSet<Object>) set).stream().map(value -> (Object) value).toList();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    Object set(List<Object> holders) {
        return HolderSet.direct((List) holders);
    }

    int costCount(Object offer) {
        return ItemStackUtils.wrap(ItemStackUtils.asCraftMirror(((MerchantOffer) offer).getCostA())).count();
    }

    boolean profile(Object rawOffer, Object rawExpectedCost, Object rawExpectedResult, int uses, int experience, float price) {
        MerchantOffer offer = (MerchantOffer) rawOffer;
        if (offer.getMaxUses() != uses || offer.getXp() != experience
                || Float.compare(offer.getPriceMultiplier(), price) != 0
                || offer.getItemCostB().isPresent()) {
            return false;
        }
        ItemStack expectedCost = (ItemStack) rawExpectedCost;
        ItemStack expectedResult = (ItemStack) rawExpectedResult;
        ItemStack first = offer.getBaseCostA();
        ItemStack output = offer.getResult();
        return first.getCount() == expectedCost.getCount()
                && output.getCount() == expectedResult.getCount()
                && ItemStack.isSameItemSameComponents(first, expectedCost)
                && ItemStack.isSameItemSameComponents(output, expectedResult);
    }
}
