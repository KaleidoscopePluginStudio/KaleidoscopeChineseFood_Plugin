package ict.minesunshineone.chinesefood.recipe;

import java.util.*;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.IngredientSelectors;
import net.kaleidoscope.lib.recipe.ItemRecipeCatalog;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;

public final class PickleJarRecipes extends ItemRecipeCatalog<PickleJarSelectors, PickleJarRecipes.Index> implements net.kaleidoscope.lib.recipe.GameplayCatalog.Recipes {
    record Index(List<PickleJarRecipe> all, Map<Integer, List<PickleJarRecipe>> bySize) { }
    private final KaleidoscopeChineseFoodPlugin plugin;

    public PickleJarRecipes(KaleidoscopeChineseFoodPlugin plugin) {
        super(plugin, "kaleidoscope_chinesefood:pickle_jar_recipes", "chinesefood pickle jar recipes", new Index(List.of(), Map.of()));
        this.plugin = plugin;
    }

    @Override
    protected PickleJarSelectors read(Key id, ConfigSection section) {
        if (section.getBoolean("requires_kitchen", false) && !plugin.getServer().getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin")) return null;
        var definition = new PickleJarSelectors(id.asString(), section.getStringList("ingredients").stream().map(PickleJarSelectors::parseGroup).toList(),
                section.getNonNullIdentifier("result").asString(), section.getInt("count", 1), section.getInt("ferment_time", 200));
        return definition;
    }

    @Override
    protected Index compile(Map<Key, PickleJarSelectors> source, IngredientSelectors selectors) {
        var all = new ArrayList<PickleJarRecipe>();
        for (var entry : source.values()) {
            if (!selectors.available(entry.result())) continue;
            var groups = selectors.resolve(entry.groups());
            if (groups.stream().noneMatch(Set::isEmpty)) {
                all.add(new PickleJarRecipe(entry.id(), groups, entry.result(), entry.count(), entry.ticks()));
            }
        }
        Map<Integer, List<PickleJarRecipe>> bySize = new HashMap<>();
        for (var recipe : all) bySize.computeIfAbsent(recipe.ingredients().size(), ignored -> new ArrayList<>()).add(recipe);
        bySize.replaceAll((count, recipes) -> List.copyOf(recipes));
        plugin.wakePickleJars();
        return new Index(List.copyOf(all), Map.copyOf(bySize));
    }

    public PickleJarRecipe match(List<PickleJarRecipe.Stack> slots) {
        int size = PickleJarRecipe.fullSlots(slots);
        if (size <= 0) return null;
        for (var recipe : index().bySize().getOrDefault(size, List.of())) {
            if (recipe.matchesFull(slots)) return recipe.allowed() ? recipe : null;
        }
        return null;
    }

    public long version() { return revision() + plugin.contentGeneration(); }

    public List<PickleJarRecipe> recipes() {
        var recipes = index().all();
        return CraftingPolicy.restricted() ? recipes.stream().filter(PickleJarRecipe::allowed).toList() : recipes;
    }
}
