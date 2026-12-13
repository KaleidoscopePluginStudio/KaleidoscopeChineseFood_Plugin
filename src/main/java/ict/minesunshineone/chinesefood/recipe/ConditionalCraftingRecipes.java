package ict.minesunshineone.chinesefood.recipe;

import net.kaleidoscope.lib.recipe.IngredientSelectors;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.Config;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;

/** Retains the existing ChineseFood parser identity while sharing CE registration ownership. */
public final class ConditionalCraftingRecipes extends net.kaleidoscope.lib.recipe.ConditionalCraftingRecipes {
    public static final Key TYPE = Key.of("kaleidoscope_chinesefood:conditional_crafting");
    private static final Key CORN = Key.of("c:crops/corn");
    private static final Key INPUT = Key.of(ChineseFoodIds.CORN_RISTRA);

    public ConditionalCraftingRecipes() {
        super(TYPE, "chinesefood conditional crafting");
    }

    @Override
    protected void parseSection(Pack pack, Path path, Key id, ConfigSection section) {
        if (!section.getString("factory", "").equals("corn_ristra_uncrafting")) {
            super.parseSection(pack, path, id, section);
            return;
        }
        if (!id.namespace().equals(TYPE.namespace())) {
            throw new IllegalArgumentException("Corn uncrafting factory must use the addon namespace");
        }
        if (!Config.enableRecipeSystem()) {
            return;
        }
        for (Key result : IngredientSelectors.members(CORN).ids()) {
            if (result.equals(INPUT)) {
                continue;
            }
            Key recipe = Key.of("kaleidoscope_chinesefood:corn_ristra_to_" + result.namespace() + "_" + result.value());
            Map<String, Object> value = Map.of(
                    "required-items", List.of(INPUT.asString(), result.asString()),
                    "recipe", Map.of(
                            "type", "shapeless",
                            "category", "misc",
                            "group", "",
                            "ingredients", List.of(INPUT.asString()),
                            "result", Map.of("id", result.asString(), "count", 6)));
            super.parseSection(pack, path, recipe, ConfigSection.of(section.path(), value));
        }
    }
}
