package ict.minesunshineone.chinesefood.recipe;

import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.plugin.config.Config;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;

/** Retains the existing ChineseFood parser identity while sharing CE registration ownership. */
public final class ConditionalCraftingRecipes extends net.kaleidoscope.lib.recipe.ConditionalCraftingRecipes {
    public static final Key TYPE = Key.of("kaleidoscope_chinesefood:conditional_crafting");
    private static final Key CORN = Key.of("c:crops/corn");
    private static final Key INPUT = Key.of(ChineseFoodIds.CORN_RISTRA);

    private final Set<Key> pendingIds = new LinkedHashSet<>();
    private volatile Set<Key> activeIds = Set.of();

    public ConditionalCraftingRecipes() {
        super(TYPE, "chinesefood conditional crafting");
    }

    public Set<Key> activeIds() {
        return this.activeIds;
    }

    @Override
    public void preProcess() {
        this.pendingIds.clear();
        super.preProcess();
    }

    @Override
    protected void parseSection(Pack pack, Path path, Key id, ConfigSection section) {
        if (!section.getString("factory", "").equals("corn_ristra_uncrafting")) {
            int before = count();
            super.parseSection(pack, path, id, section);
            if (count() > before) {
                this.pendingIds.add(id);
            }
            return;
        }
        if (!id.namespace().equals(TYPE.namespace())) {
            throw new IllegalArgumentException("Corn uncrafting factory must use the addon namespace");
        }
        if (!Config.enableRecipeSystem()) {
            return;
        }
        for (Key result : CraftEngine.instance().itemManager().itemIdsByTag(CORN).stream().map(item -> item.key()).distinct().toList()) {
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
            int before = count();
            super.parseSection(pack, path, recipe, ConfigSection.of(section.path(), value));
            if (count() > before) {
                this.pendingIds.add(recipe);
            }
        }
    }

    @Override
    public void postProcess() {
        this.activeIds = Set.copyOf(this.pendingIds);
        super.postProcess();
    }

    @Override
    public void close() {
        this.activeIds = Set.of();
        super.close();
    }
}
