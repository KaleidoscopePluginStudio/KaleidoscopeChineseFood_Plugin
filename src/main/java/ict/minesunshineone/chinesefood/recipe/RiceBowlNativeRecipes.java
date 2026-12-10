package ict.minesunshineone.chinesefood.recipe;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.kaleidoscope.lib.compat.RecipeCompat;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.item.recipe.BukkitRecipeManager;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Register the source's special recipe before CE finalizes native crafting and book data. */
public final class RiceBowlNativeRecipes implements Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final Set<String> registeredIds = ConcurrentHashMap.newKeySet();
    private final Function<Recipe, Object> converter = recipe -> {
        RiceBowlRecipe riceBowl = (RiceBowlRecipe) recipe;
        this.registeredIds.add(riceBowl.id().asString());
        return RecipeCompat.createSpecialShapeless(riceBowl);
    };

    public RiceBowlNativeRecipes(JavaPlugin plugin) {
        this.plugin = plugin;
        if (BukkitRecipeManager.RECIPE_GENERATOR.putIfAbsent(RiceBowlRecipe.ID, this.converter) != null) {
            throw new IllegalStateException("A native converter is already installed for " + RiceBowlRecipe.ID);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void joined(PlayerJoinEvent event) {
        forgetLegacyEntries(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void reloaded(CraftEngineReloadEvent event) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            SafeScheduler.runEntity(this.plugin, player, () -> forgetLegacyEntries(player));
        }
    }

    private void forgetLegacyEntries(Player player) {
        for (NamespacedKey known : List.copyOf(player.getDiscoveredRecipes())) {
            String key = known.toString();
            if (this.registeredIds.contains(key)
                    || CraftEngine.instance().recipeManager().recipeById(Key.of(key)).orElse(null) instanceof RiceBowlRecipe) {
                player.undiscoverRecipe(known);
            }
        }
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(this);
        BukkitRecipeManager.RECIPE_GENERATOR.remove(RiceBowlRecipe.ID, this.converter);
        this.registeredIds.clear();
    }
}
