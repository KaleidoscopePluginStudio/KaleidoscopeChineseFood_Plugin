package ict.minesunshineone.chinesefood.recipe;

import ict.minesunshineone.addons.util.SourceItems;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Source wrappers use native rewards; only the inventory gate bridges CE's suppressed custom-item trigger. */
public final class SourceRecipeUnlocks implements Listener {
    private record Rule(NamespacedKey advancement,String criterion,NamespacedKey recipe,String item,Key tag,List<String> fallback) { }
    private final JavaPlugin plugin;
    private final List<Rule> rules;
    private final Map<NamespacedKey,Rule> byRecipe;
    private volatile Map<String,List<Rule>> byItem=Map.of();
    public SourceRecipeUnlocks(JavaPlugin plugin){
        this.plugin=plugin;
        var config=YamlConfiguration.loadConfiguration(new InputStreamReader(Objects.requireNonNull(plugin.getResource("source-recipe-unlocks.json")),StandardCharsets.UTF_8));
        List<Rule> parsed=new ArrayList<>();
        for(var row:config.getMapList("rules")){
            var advancement=Objects.requireNonNull(NamespacedKey.fromString(row.get("advancement").toString()));var recipe=Objects.requireNonNull(NamespacedKey.fromString(row.get("recipe").toString()));
            String criterion=row.get("criterion").toString(),item=row.containsKey("item")?row.get("item").toString():null;Key tag=row.containsKey("tag")?Key.of(row.get("tag").toString()):null;
            if(!advancement.getNamespace().equals("kaleidoscope_chinesefood")||!advancement.getKey().startsWith("recipes/")||!recipe.getNamespace().equals("kaleidoscope_chinesefood")||criterion.isBlank()||(item==null)==(tag==null))throw new IllegalArgumentException("Invalid source recipe unlock rule");
            var fallback=row.get("fallback_items") instanceof List<?> values?values.stream().map(Object::toString).toList():List.<String>of();
            parsed.add(new Rule(advancement,criterion,recipe,item,tag,fallback));
        }
        rules=List.copyOf(parsed);
        Map<NamespacedKey,Rule> recipes=new HashMap<>();for(var rule:rules)if(recipes.put(rule.recipe,rule)!=null)throw new IllegalArgumentException("Duplicate source recipe wrapper");byRecipe=Map.copyOf(recipes);
    }
    @EventHandler(priority=EventPriority.MONITOR)public void reload(CraftEngineReloadEvent event){
        Map<String,List<Rule>> prepared=new HashMap<>();
        var items=CraftEngine.instance().itemManager();
        var kitchen=Bukkit.getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin");
        for(var rule:rules){
            Set<String> inputs=new HashSet<>();
            if(rule.item!=null)inputs.add(rule.item);
            else {
                // The retained recipe's logical tags can contain items from other addons while
                // CE's own tag index is empty. Do not substitute a stale generator fallback for
                // a configured Kitchen tag, but also accept explicit CE provider membership.
                if(!kitchen||!KitchenTags.collect(rule.tag,items.allItemIds(),inputs))inputs.addAll(rule.fallback);
                items.itemIdsByTag(rule.tag).forEach(key->inputs.add(key.key().asString()));
            }
            for(String input:inputs)prepared.computeIfAbsent(input,ignored->new ArrayList<>()).add(rule);
        }
        prepared.replaceAll((id,values)->List.copyOf(values));byItem=Map.copyOf(prepared);
    }
    // Keep the optional Kitchen linkage out of the no-Kitchen reload path.
    private static final class KitchenTags {
        static boolean collect(Key tag,Iterable<Key> itemIds,Set<String> inputs){
            var registry=net.kaleidoscope.cookery.api.ItemTags.instance();
            if(!registry.exists(tag))return false;
            for(var itemId:itemIds)if(registry.matchesId(tag,itemId))inputs.add(itemId.asString());
            return true;
        }
    }
    @EventHandler(priority=EventPriority.MONITOR)public void changed(PlayerInventorySlotChangeEvent event){
        var player=event.getPlayer();var stack=event.getNewItemStack();
        if(!plugin.isEnabled()||stack.isEmpty()||!player.isValid()||!Bukkit.isOwnedByCurrentRegion(player))return;
        var candidates=byItem.get(SourceItems.id(stack));if(candidates==null)return;
        for(var rule:candidates){
            var advancement=Bukkit.getAdvancement(rule.advancement);if(advancement==null)continue;
            var progress=player.getAdvancementProgress(advancement);
            if(progress.isDone()||progress.getAwardedCriteria().contains(rule.criterion)||Bukkit.getRecipe(rule.recipe)==null)continue;
            progress.awardCriteria(rule.criterion);
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)public void discovered(PlayerRecipeDiscoverEvent event){
        var rule=byRecipe.get(event.getRecipe());var player=event.getPlayer();
        if(rule==null||!plugin.isEnabled()||!player.isValid()||!Bukkit.isOwnedByCurrentRegion(player))return;
        var advancement=Bukkit.getAdvancement(rule.advancement);
        if(advancement==null||player.getAdvancementProgress(advancement).isDone())return;
        // Discovery fires before the book changes; defer once to observe its committed, uncancelled result.
        player.getScheduler().run(plugin,task->{
            if(!plugin.isEnabled()||!player.isValid()||!player.hasDiscoveredRecipe(rule.recipe)||Bukkit.getRecipe(rule.recipe)==null)return;
            var current=Bukkit.getAdvancement(rule.advancement);
            if(current!=null&&!player.getAdvancementProgress(current).isDone())player.getAdvancementProgress(current).awardCriteria("has_the_recipe");
        },null);
    }
}
