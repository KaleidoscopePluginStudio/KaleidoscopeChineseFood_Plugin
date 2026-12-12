package ict.minesunshineone.chinesefood.compat;

import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.loot.LootContext;

/** Source 1.21.1 master trade: one level roll sets both the native enchantment budget and price. */
final class ChefEquipmentTradeCompat {
    private ChefEquipmentTradeCompat() { }

    static Object create(Object rawContext, Object rawResult, int basePrice, int uses, int xp, float multiplier) {
        LootContext context = (LootContext) rawContext;
        return createLegacy(context.getLevel().registryAccess(), context.getRandom(), rawResult, basePrice, uses, xp, multiplier);
    }

    static Object createLegacy(RegistryAccess registry, Object rawRandom, Object rawResult,
                               int basePrice, int uses, int xp, float multiplier) {
        RandomSource rng = (RandomSource) rawRandom;
        int budget = 5 + rng.nextInt(15);
        Optional<HolderSet.Named<Enchantment>> allowed = ((HolderLookup.Provider) registry).lookupOrThrow(Registries.ENCHANTMENT)
                .get(EnchantmentTags.ON_TRADED_EQUIPMENT);
        ItemStack enchanted = EnchantmentHelper.enchantItem(rng, ((ItemStack) rawResult).copy(), budget, registry, allowed);
        return new MerchantOffer(new ItemCost(Items.EMERALD, Math.min(basePrice + budget, 64)), enchanted, uses, xp, multiplier);
    }
}
