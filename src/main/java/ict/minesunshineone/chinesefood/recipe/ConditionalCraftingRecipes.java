package ict.minesunshineone.chinesefood.recipe;

import net.kaleidoscope.lib.recipe.IngredientSelectors;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import ict.minesunshineone.chinesefood.plugin.FestivalSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.Config;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/** Retains the existing ChineseFood parser identity while sharing CE registration ownership. */
public final class ConditionalCraftingRecipes extends net.kaleidoscope.lib.recipe.ConditionalCraftingRecipes {
    public static final Key TYPE = Key.of("kaleidoscope_chinesefood:conditional_crafting");
    private static final Key CORN = Key.of("c:crops/corn");
    private static final Key INPUT = Key.of(ChineseFoodIds.CORN_RISTRA);

    private final Plugin plugin;
    private int uncraftCount = FestivalSettings.CORN_COST;

    public ConditionalCraftingRecipes() {
        this(null);
    }

    public ConditionalCraftingRecipes(Plugin plugin) {
        super(TYPE, "chinesefood conditional crafting");
        this.plugin = plugin;
    }

    @Override
    public void preProcess() {
        super.preProcess();
        if (plugin == null) return;
        // CE parses before CraftEngineReloadEvent. Read an isolated snapshot once, not
        // JavaPlugin's previous config or a live Bukkit configuration on a parser thread.
        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        try {
            YamlConfiguration config = new YamlConfiguration();
            if (Files.exists(file)) config.loadFromString(Files.readString(file));
            uncraftCount = FestivalSettings.cornCount(config);
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException error) {
            plugin.getLogger().warning("config.yml: corn-ristra.uncraft-count 保留上次设置: " + error.getMessage());
        }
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
        if (!net.kaleidoscope.lib.recipe.CraftingPolicy.allowed(id.asString(), null)) return;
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
                            "result", Map.of("id", result.asString(), "count", uncraftCount)));
            super.parseSection(pack, path, recipe, ConfigSection.of(section.path(), value));
        }
    }
}
