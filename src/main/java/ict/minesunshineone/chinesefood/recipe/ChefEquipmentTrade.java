package ict.minesunshineone.chinesefood.recipe;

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

import java.util.Optional;

/** Source 1.21.1 master trade: one level roll sets both the native enchantment budget and price. */
final class ChefEquipmentTrade {
    Object create(Object rawContext, Object rawResult, int basePrice, int uses, int xp, float multiplier) {
        LootContext context = (LootContext) rawContext;
        RandomSource rng = context.getRandom();
        RegistryAccess registry = context.getLevel().registryAccess();
        int budget = 5 + rng.nextInt(15);
        Optional<HolderSet.Named<Enchantment>> allowed = registry.lookupOrThrow(Registries.ENCHANTMENT)
                .get(EnchantmentTags.ON_TRADED_EQUIPMENT);
        ItemStack enchanted = EnchantmentHelper.enchantItem(rng, ((ItemStack) rawResult).copy(), budget, registry, allowed);
        return new MerchantOffer(new ItemCost(Items.EMERALD, Math.min(basePrice + budget, 64)), enchanted, uses, xp, multiplier);
    }
}
