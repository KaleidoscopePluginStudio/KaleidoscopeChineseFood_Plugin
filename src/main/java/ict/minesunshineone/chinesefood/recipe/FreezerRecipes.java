package ict.minesunshineone.chinesefood.recipe;

import net.kaleidoscope.lib.item.Items;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public final class FreezerRecipes extends IdSectionConfigParser {
    public record Recipe(boolean top, Set<String> inputs, String result, int baseTime) { }
    private final KaleidoscopeChineseFoodPlugin plugin;
    private final LoadingStage stage = new LoadingStage("chinesefood freezer recipes");
    private final Map<Key, Recipe> pending = new LinkedHashMap<>();
    private record Index(Map<Key, Recipe> top, Map<Key, Recipe> bottom, Map<Key, Recipe> entries) { }
    private final AtomicLong revision = new AtomicLong();
    private volatile Index recipes = new Index(Map.of(), Map.of(), Map.of());
    private boolean failed;
    public FreezerRecipes(KaleidoscopeChineseFoodPlugin plugin) { this.plugin = plugin; }
    @Override public Key type() { return Key.of("kaleidoscope_chinesefood:freezer_recipes"); }
    @Override public String[] sectionId() { return new String[]{type().asString()}; }
    @Override public LoadingStage loadingStage() { return stage; }
    @Override public List<LoadingStage> dependencies() { return List.of(LoadingStages.ITEM); }
    @Override public int count() { return pending.size(); }
    @Override public void preProcess() { pending.clear(); clearIdToPath(); failed = false; }
    @Override public void setErrorHandler(Consumer<ResourceException> handler) { super.setErrorHandler(error -> { failed = true; handler.accept(error); }); }
    @Override protected void parseSection(Pack pack, Path path, Key id, ConfigSection data) {
        if (data.getBoolean("requires_kitchen", false) && !plugin.getServer().getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin")) return;
        String mode = data.getNonNullString("mode");
        if (!mode.equals("refrigerating") && !mode.equals("freezing")) throw new IllegalArgumentException("Unknown freezer zone: " + mode);
        boolean top = mode.equals("refrigerating");
        Set<String> inputs = new LinkedHashSet<>(data.getStringList("ingredients")); String result = data.getNonNullIdentifier("result").asString();
        if (inputs.isEmpty()) throw new IllegalArgumentException("Empty freezer input");
        for (String input : inputs) {
            if (!input.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || Items.create(input, 1) == null) throw new IllegalArgumentException("Unregistered freezer input: " + input);
        }
        if (Items.create(result, 1) == null) throw new IllegalArgumentException("Unregistered freezer output: " + result);
        int base = data.getInt("base_time", 100); FreezerProgress.required(base, 99);
        if (pending.values().stream().anyMatch(recipe -> recipe.top == top && recipe.inputs.stream().anyMatch(inputs::contains))) throw new IllegalArgumentException("Overlapping freezer recipes");
        pending.put(id, new Recipe(top, Set.copyOf(inputs), result, base));
    }
    @Override public void postProcess() {
        if (!failed) {
            Map<Key, Recipe> top = new HashMap<>(), bottom = new HashMap<>();
            for (var recipe : pending.values()) for (String input : recipe.inputs)
                (recipe.top ? top : bottom).put(Key.of(input), recipe);
            recipes = new Index(Map.copyOf(top), Map.copyOf(bottom), Map.copyOf(pending));
            revision.incrementAndGet();
        }
        else plugin.getLogger().warning("Freezer recipe reload failed; retaining previous snapshot.");
    }
    public long revision() { return revision.get(); }
    public Recipe match(boolean top, String input) { return match(top, Key.of(input)); }
    public Recipe match(boolean top, Key input) { var current = recipes; return (top ? current.top : current.bottom).get(input); }
    public Map<Key,Recipe> recipes(){return recipes.entries;}
}
