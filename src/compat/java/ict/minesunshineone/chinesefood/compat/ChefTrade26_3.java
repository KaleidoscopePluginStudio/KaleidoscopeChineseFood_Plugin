package ict.minesunshineone.chinesefood.compat;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.TradeCost;
import net.minecraft.world.item.trading.VillagerTrade;
import net.momirealms.craftengine.core.item.Item;

/** Isolated MC 26.3+ VillagerTrade / TradeCost builder. Never loaded on MC 1.21.1-26.2. */
final class ChefTrade26_3 {
    private ChefTrade26_3() { }

    static CompatBridge.BuiltTrade build(Item input, Item output, int maxUses, int xp, float multiplier) {
        ItemStack stack = (ItemStack) input.minecraftItem();
        TradeCost base = new TradeCost(stack.getItem(), input.count());
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        DataComponentExactPredicate required = data == null
                ? base.components()
                : DataComponentExactPredicate.expect(DataComponents.CUSTOM_DATA, data);
        TradeCost nativeCost = new TradeCost(base.item(), base.count(), required);
        ItemStack outputStack = (ItemStack) output.minecraftItem();
        VillagerTrade built = VillagerTrade.builder(
                nativeCost, ItemStackTemplate.fromStack(outputStack), maxUses, xp, multiplier).build();
        ItemStack expected = new ItemCost(base.item(), input.count(), required).itemStack();
        return new CompatBridge.BuiltTrade(built, Holder.direct(built), expected, outputStack);
    }

    @SuppressWarnings("unchecked")
    static List<Object> holders(Object set) {
        return ((HolderSet<Object>) set).stream().map(value -> (Object) value).toList();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static Object holderSet(List<Object> holders) {
        return HolderSet.direct((List) holders);
    }
}
