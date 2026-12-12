package ict.minesunshineone.chinesefood.compat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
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

/**
 * Isolated MC 26.1+ VillagerTrade / TradeCost builder. Never loaded on MC 1.21.1-1.21.11.
 * Dynamically adapts TradeCost.count() (NumberProvider on 26.1-26.2 vs Holder&lt;ContextIntProvider&gt; on 26.3+)
 * and VillagerTrade construction (7-arg ctor on 26.1-26.2 vs VillagerTrade.builder() on 26.3+).
 */
final class ChefTrade26_3 {
    private static final Method TRADE_COST_COUNT;
    private static final Constructor<TradeCost> TRADE_COST_CTOR;
    private static final Method TRADE_BUILDER;
    private static final Method TRADE_BUILDER_BUILD;
    private static final Constructor<VillagerTrade> TRADE_CTOR_7;

    static {
        try {
            TRADE_COST_COUNT = TradeCost.class.getMethod("count");
            TRADE_COST_CTOR = TradeCost.class.getConstructor(
                    Holder.class, TRADE_COST_COUNT.getReturnType(), DataComponentExactPredicate.class);

            Method builderMethod = null;
            Method buildMethod = null;
            Constructor<VillagerTrade> ctor7 = null;
            try {
                builderMethod = VillagerTrade.class.getMethod(
                        "builder", TradeCost.class, ItemStackTemplate.class, int.class, int.class, float.class);
                buildMethod = builderMethod.getReturnType().getMethod("build");
            } catch (NoSuchMethodException absentBefore26_3) {
                ctor7 = VillagerTrade.class.getConstructor(
                        TradeCost.class, ItemStackTemplate.class, int.class, int.class, float.class,
                        Optional.class, List.class);
            }
            TRADE_BUILDER = builderMethod;
            TRADE_BUILDER_BUILD = buildMethod;
            TRADE_CTOR_7 = ctor7;
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private ChefTrade26_3() { }

    static CompatBridge.BuiltTrade build(Item input, Item output, int maxUses, int xp, float multiplier) {
        ItemStack stack = (ItemStack) input.minecraftItem();
        TradeCost base = new TradeCost(stack.getItem(), input.count());
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        DataComponentExactPredicate required = data == null
                ? base.components()
                : DataComponentExactPredicate.expect(DataComponents.CUSTOM_DATA, data);
        ItemStack outputStack = (ItemStack) output.minecraftItem();
        try {
            TradeCost nativeCost = TRADE_COST_CTOR.newInstance(base.item(), TRADE_COST_COUNT.invoke(base), required);
            ItemStackTemplate template = ItemStackTemplate.fromNonEmptyStack(outputStack);
            VillagerTrade built;
            if (TRADE_BUILDER != null) {
                Object builder = TRADE_BUILDER.invoke(null, nativeCost, template, maxUses, xp, multiplier);
                built = (VillagerTrade) TRADE_BUILDER_BUILD.invoke(builder);
            } else {
                built = TRADE_CTOR_7.newInstance(
                        nativeCost, template, maxUses, xp, multiplier, Optional.empty(), List.of());
            }
            ItemStack expected = new ItemCost(base.item(), input.count(), required).itemStack();
            return new CompatBridge.BuiltTrade(built, Holder.direct(built), expected, outputStack);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot build native VillagerTrade", error);
        }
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
