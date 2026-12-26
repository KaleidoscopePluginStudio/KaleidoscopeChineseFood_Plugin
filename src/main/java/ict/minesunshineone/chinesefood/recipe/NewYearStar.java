package ict.minesunshineone.chinesefood.recipe;

import ict.minesunshineone.chinesefood.event.NewYearFireworks;
import java.util.ArrayList;
import java.util.List;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.item.ItemBuildContext;
import net.momirealms.craftengine.core.item.recipe.CustomShapelessRecipe;
import net.momirealms.craftengine.core.item.recipe.input.CraftingInput;
import net.momirealms.craftengine.core.item.recipe.input.RecipeInput;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkEffectMeta;

/** Special recipe: one Fu, one gunpowder, any dyes, optionally one diamond and one glowstone dust. */
public final class NewYearStar extends CustomShapelessRecipe {
    public static final Key ID = Key.of("kaleidoscope_chinesefood:new_year_firework_star");
    private NewYearStar(CustomShapelessRecipe base) {
        super(base.id(), base.showNotification(), base.result(), base.visualResult(), base.group(), base.category(),
                base.ingredientsInUse(), base.functions(), base.hasCondition() ? base::canUse : null, true, false);
    }
    @Override public Key serializerType() { return ID; }
    @Override public boolean requiresInput() { return true; }
    private FireworkEffect effect(RecipeInput source) {
        if (!(source instanceof CraftingInput input) || input.size() < 3 || !CraftingPolicy.allowed(id().asString(), "minecraft:firework_star")) return null;
        boolean fu = false, powder = false, trail = false, flicker = false;
        List<Color> colors = new ArrayList<>();
        for (var slot : input) {
            if (slot.isEmpty()) continue;
            String key = slot.item().id().asString();
            switch (key) {
                case "kaleidoscope_chinesefood:fu_character" -> { if (fu) return null; fu = true; }
                case "minecraft:gunpowder" -> { if (powder) return null; powder = true; }
                case "minecraft:diamond" -> { if (trail) return null; trail = true; }
                case "minecraft:glowstone_dust" -> { if (flicker) return null; flicker = true; }
                default -> {
                    if (!key.startsWith("minecraft:") || !key.endsWith("_dye")) return null;
                    try { colors.add(DyeColor.valueOf(key.substring(10,key.length()-4).toUpperCase(java.util.Locale.ROOT)).getFireworkColor()); }
                    catch (IllegalArgumentException invalid) { return null; }
                }
            }
        }
        if (!fu || !powder || colors.isEmpty()) return null;
        return FireworkEffect.builder().with(FireworkEffect.Type.BURST).withColor(colors).trail(trail).flicker(flicker).build();
    }
    @Override public boolean matches(RecipeInput source) { return effect(source) != null; }
    @Override public Item assemble(RecipeInput source, ItemBuildContext context) {
        var effect = effect(source);
        if (effect == null) return Item.empty();
        var star = new ItemStack(Material.FIREWORK_STAR);
        var meta = (FireworkEffectMeta) star.getItemMeta();
        meta.setEffect(effect);
        NewYearFireworks.mark(meta);
        star.setItemMeta(meta);
        return ItemStackUtils.wrap(star);
    }
    public static final class Serializer extends CustomShapelessRecipe.Serializer {
        @Override public CustomShapelessRecipe readConfig(Key id, ConfigSection section) {
            return new NewYearStar(super.readConfig(id, section));
        }
    }
}
