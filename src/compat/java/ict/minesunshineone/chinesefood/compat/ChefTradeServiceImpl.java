package ict.minesunshineone.chinesefood.compat;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.momirealms.craftengine.core.item.Item;
import org.bukkit.entity.Villager;

/** Implements {@link CompatBridge.ChefTradeService} across MC 1.21.1-26.3. */
final class ChefTradeServiceImpl implements CompatBridge.ChefTradeService {
    private static final boolean USES_VILLAGER_TRADE =
            EntityClassResolver.resolveOptional("net.minecraft.world.item.trading.VillagerTrade") != null;

    private final ChefTradePreviewCompat preview = new ChefTradePreviewCompat();

    ChefTradeServiceImpl() {
        if (!USES_VILLAGER_TRADE) {
            ChefTradeLegacy.preinstallChefWrapper();
        }
    }

    static boolean usesVillagerTrade() {
        return USES_VILLAGER_TRADE;
    }

    @Override
    public CompatBridge.BuiltTrade buildTrade(Item input, Item output, int maxUses, int xp, float multiplier) {
        if (USES_VILLAGER_TRADE) {
            return ChefTrade26_3.build(input, output, maxUses, xp, multiplier);
        }
        return ChefTradeLegacy.build(input, output, maxUses, xp, multiplier);
    }

    @Override
    public List<Object> holders(Object set) {
        return ChefTrade26_3.holders(set);
    }

    @Override
    public Object holderSet(List<Object> holders) {
        return ChefTrade26_3.holderSet(holders);
    }

    @Override
    public int costCount(Object offer) {
        return ((MerchantOffer) offer).getCostA().getCount();
    }

    @Override
    public Object stackItemType(Object rawStack) {
        return ((ItemStack) rawStack).getItem();
    }

    @Override
    public Object offerResultItemType(Object offer) {
        return ((MerchantOffer) offer).getResult().getItem();
    }

    @Override
    public boolean profile(Object rawOffer, Object rawExpectedCost, Object rawExpectedResult, int uses, int experience, float price) {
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

    @Override
    public Object createEnchantedEquipmentOffer(Object rawContext, Object rawResult, int basePrice, int uses, int xp, float multiplier) {
        return ChefEquipmentTradeCompat.create(rawContext, rawResult, basePrice, uses, xp, multiplier);
    }

    @Override
    public Object projectOffers(Object rawPlayer, int containerId, Object authoritative, BiFunction<Villager, Object, Item> ingredient) {
        return this.preview.project(rawPlayer, containerId, authoritative, ingredient);
    }

    @Override
    public void syncLegacyTrades(List<CompatBridge.ChefTradeSpec> entries, Consumer<Object> onOfferCreated) {
        if (!USES_VILLAGER_TRADE) {
            ChefTradeLegacy.syncTrades(entries, onOfferCreated);
        }
    }

    @Override
    public void clearLegacyTrades() {
        if (!USES_VILLAGER_TRADE) {
            ChefTradeLegacy.clearTrades();
        }
    }

    @Override
    public AutoCloseable installHooks(
            BooleanSupplier active,
            BooleanSupplier hasCosts,
            BiFunction<Object, Object, Object> poolCallback,
            CompatBridge.ChefOfferCallback offerCallback,
            CompatBridge.ChefCostCallback costCallback,
            CompatBridge.ChefPreviewCallback previewCallback) {
        return new ChefTradeHooksCompat(active, hasCosts, poolCallback, offerCallback, costCallback, previewCallback);
    }
}
