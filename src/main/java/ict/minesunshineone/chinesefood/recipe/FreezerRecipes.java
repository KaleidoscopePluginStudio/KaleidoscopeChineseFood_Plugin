package ict.minesunshineone.chinesefood.recipe;

import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.IntegrationStatus;
import net.kaleidoscope.lib.plugin.RetainingSectionParser;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.ProcessingQuality;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import java.nio.file.Path;
import java.util.*;

public final class FreezerRecipes extends RetainingSectionParser implements net.kaleidoscope.lib.recipe.GameplayCatalog.Recipes {
    public record Recipe(boolean top, Set<String> inputs, String result, int baseTime, ProcessingQuality quality, String id) {
        public Recipe(boolean top, Set<String> inputs, String result, int baseTime, ProcessingQuality quality) {
            this(top, inputs, result, baseTime, quality, null);
        }

        public Recipe(boolean top, Set<String> inputs, String result, int baseTime) {
            this(top, inputs, result, baseTime, null);
        }

        boolean available() { return quality == null || quality.available(); }
        boolean allowed() { return available() && (id == null ? CraftingPolicy.allowedResult(result) : CraftingPolicy.allowed(id, result)); }
    }
    private final KaleidoscopeChineseFoodPlugin plugin;
    private final LoadingStage stage = new LoadingStage("chinesefood freezer recipes");
    private final Map<Key, Recipe> pending = new LinkedHashMap<>();
    private record Index(Map<Key, Recipe> top, Map<Key, Recipe> bottom, Map<Key, Recipe> entries, long revision) { }
    private final Set<String> topInputs = new HashSet<>(), bottomInputs = new HashSet<>();
    private volatile Index recipes = new Index(Map.of(), Map.of(), Map.of(), 0);
    public FreezerRecipes(KaleidoscopeChineseFoodPlugin plugin) {
        this.plugin = plugin;
        IntegrationStatus.register(plugin, "冰箱品质继承", () -> {
            long count = recipes().values().stream().filter(recipe -> recipe.quality() != null).count();
            return count == 0 ? "未启用（无可用配方）" : "已启用 " + count + " 条配方";
        });
    }
    @Override public Key type() { return Key.of("kaleidoscope_chinesefood:freezer_recipes"); }
    @Override public String[] sectionId() { return new String[]{type().asString()}; }
    @Override public LoadingStage loadingStage() { return stage; }
    @Override public List<LoadingStage> dependencies() { return List.of(LoadingStages.ITEM); }
    @Override public int count() { return pending.size(); }
    @Override public void preProcess() {
        pending.clear();
        topInputs.clear();
        bottomInputs.clear();
        clearIdToPath();
    }
    @Override protected void parseSection(Pack pack, Path path, Key id, ConfigSection data) {
        if (data.getBoolean("requires_kitchen", false) && !plugin.getServer().getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin")) return;
        String mode = data.getNonNullString("mode");
        if (!mode.equals("refrigerating") && !mode.equals("freezing")) throw new IllegalArgumentException("Unknown freezer zone: " + mode);
        boolean top = mode.equals("refrigerating");
        Set<String> inputs = new LinkedHashSet<>(data.getStringList("ingredients"));
        String result = data.getNonNullIdentifier("result").asString();
        if (inputs.isEmpty()) throw new IllegalArgumentException("Empty freezer input");
        ProcessingQuality quality = null;
        if (data.containsKey("preserve_quality")) {
            if (inputs.size() != 1) throw new IllegalArgumentException("A quality route requires one exact input");
            quality = new ProcessingQuality(data.getNonNullString("preserve_quality"), inputs.iterator().next(), result);
            // Unavailable integrations must not reserve inputs or invalidate ordinary recipes.
            if (!quality.available() || !itemsPresent(quality)) return;
        } else {
            for (String input : inputs) {
                if (!input.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || Items.create(input, 1) == null) throw new IllegalArgumentException("Unregistered freezer input: " + input);
            }
            if (Items.create(result, 1) == null) throw new IllegalArgumentException("Unregistered freezer output: " + result);
        }
        int base = data.getInt("base_time", 100); FreezerProgress.required(base, 99);
        Set<String> seen = top ? topInputs : bottomInputs;
        for (String input : inputs) {
            if (!seen.add(input)) throw new IllegalArgumentException("Overlapping freezer input: " + input);
        }
        pending.put(id, new Recipe(top, Set.copyOf(inputs), result, base, quality, id.asString()));
    }
    private static boolean itemsPresent(ProcessingQuality route) {
        return Items.create(route.input(), 1) != null && Items.create(route.output(), 1) != null;
    }
    @Override public void postProcess() {
        Map<Key, Recipe> entries = pending;
        if (loadFailed()) {
            plugin.getLogger().warning("Freezer recipe reload failed; retaining previous snapshot.");
            // CE items can disappear even if a different recipe prevented this catalogue from loading.
            entries = new LinkedHashMap<>(recipes.entries);
            boolean removed = entries.values().removeIf(r -> r.quality != null && (!r.available() || !itemsPresent(r.quality)));
            if (!removed) return;
        }
        Map<Key, Recipe> top = new HashMap<>(), bottom = new HashMap<>();
        for (var recipe : entries.values()) for (String input : recipe.inputs)
            (recipe.top ? top : bottom).put(Key.of(input), recipe);
        recipes = new Index(Map.copyOf(top), Map.copyOf(bottom), Map.copyOf(entries), recipes.revision() + 1);
        plugin.wakeFreezers();
    }
    public long revision() { return recipes.revision() + ProcessingQuality.revision() + plugin.contentGeneration(); }
    public Recipe match(boolean top, String input) { return match(top, Key.of(input)); }
    public Recipe match(boolean top, Key input) {
        var current = recipes;
        var recipe = (top ? current.top : current.bottom).get(input);
        return recipe != null && recipe.allowed() ? recipe : null;
    }
    public Map<Key, Recipe> recipes() {
        var current = recipes.entries;
        for (Recipe recipe : current.values()) {
            if (!recipe.allowed()) {
                var visible = new LinkedHashMap<>(current);
                visible.values().removeIf(r -> !r.allowed());
                return Map.copyOf(visible);
            }
        }
        return current;
    }
}
