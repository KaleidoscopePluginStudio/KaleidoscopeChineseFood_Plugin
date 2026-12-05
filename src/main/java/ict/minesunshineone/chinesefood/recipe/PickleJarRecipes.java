package ict.minesunshineone.chinesefood.recipe;

import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import ict.minesunshineone.addons.util.SourceItems;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.event.*;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class PickleJarRecipes extends IdSectionConfigParser implements Listener {
    private record Published(List<PickleJarSelectors> source, List<PickleJarRecipe> resolved, long revision) { }
    private final KaleidoscopeChineseFoodPlugin plugin;
    private final LoadingStage stage = new LoadingStage("chinesefood pickle jar recipes");
    private final Map<Key, PickleJarSelectors> pending = new LinkedHashMap<>();
    private volatile Published published = new Published(List.of(), List.of(), 0);
    private boolean failed;

    public PickleJarRecipes(KaleidoscopeChineseFoodPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override public Key type() { return Key.of("kaleidoscope_chinesefood:pickle_jar_recipes"); }
    @Override public String[] sectionId() { return new String[]{type().asString()}; }
    @Override public LoadingStage loadingStage() { return stage; }
    @Override public List<LoadingStage> dependencies() { return List.of(LoadingStages.ITEM); }
    @Override public int count() { return pending.size(); }
    @Override public void preProcess() { pending.clear(); clearIdToPath(); failed = false; }
    @Override public void setErrorHandler(Consumer<ResourceException> handler) { super.setErrorHandler(error -> { failed = true; handler.accept(error); }); }

    @Override protected void parseSection(Pack pack, Path path, Key id, ConfigSection section) {
        if (section.getBoolean("requires_kitchen", false) && !plugin.getServer().getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin")) return;
        var definition = new PickleJarSelectors(id.asString(), section.getStringList("ingredients").stream().map(PickleJarSelectors::parseGroup).toList(),
                section.getNonNullIdentifier("result").asString(), section.getInt("count", 1), section.getInt("ferment_time", 200));
        if (SourceItems.create(definition.result(), 1) == null) throw new IllegalArgumentException("Unregistered pickle-jar result: " + definition.result());
        for (var group : definition.groups()) for (String input : group)
            if (!input.startsWith("#") && SourceItems.create(input, 1) == null)
                throw new IllegalArgumentException("Unregistered pickle-jar ingredient: " + input);
        pending.put(id, definition);
    }

    @Override public synchronized void postProcess() {
        if (!failed) refresh(List.copyOf(pending.values()));
        else plugin.getLogger().warning("Pickle jar recipe reload failed; retaining previous snapshot.");
    }

    private void refresh(List<PickleJarSelectors> source) {
        try {
            var resolved = PickleJarSelectors.resolve(source, PickleJarRecipes::tagMembers);
            published = new Published(source, resolved, published.revision() + 1);
        } catch (RuntimeException error) {
            plugin.getLogger().log(Level.WARNING, "Pickle jar tag resolution failed; retaining previous snapshot.", error);
        }
    }

    private static Set<String> tagMembers(String id) {
        var result = new LinkedHashSet<String>();
        // Read the loaded world's native datapack tag, not CE's cached vanilla item tags.
        var vanilla = Bukkit.getTag(Tag.REGISTRY_ITEMS, Objects.requireNonNull(NamespacedKey.fromString(id)), Material.class);
        if (vanilla != null) vanilla.getValues().forEach(item -> result.add(item.getKey().toString()));
        CraftEngine.instance().itemManager().customItemIdsByTag(Key.of(id)).forEach(item -> result.add(item.key().asString()));
        return result;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public synchronized void nativeReload(ServerResourcesReloadedEvent ignored) {
        if (!CraftEngine.instance().isReloading()) refresh(published.source());
    }

    public PickleJarRecipe match(List<PickleJarRecipe.Stack> slots) { return recipes().stream().filter(recipe -> recipe.matches(slots)).findFirst().orElse(null); }
    public long revision() { return published.revision(); }
    public List<PickleJarRecipe> recipes() { return published.resolved(); }
}
