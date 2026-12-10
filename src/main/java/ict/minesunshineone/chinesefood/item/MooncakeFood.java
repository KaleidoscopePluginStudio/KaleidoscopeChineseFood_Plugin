package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.addons.effect.CEEffectFunctions;
import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.chinesefood.block.behavior.MooncakeBehavior;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import org.bukkit.Registry;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import org.bukkit.event.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class MooncakeFood implements Listener {
    private final KaleidoscopeChineseFoodPlugin plugin;
    private record Choice(String id,PotionEffectType vanilla){}
    private volatile List<Choice> positive=List.of();
    public MooncakeFood(KaleidoscopeChineseFoodPlugin plugin) { this.plugin = plugin;reload(); }
    @EventHandler public void reload(net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent event){reload();}
    @EventHandler public void pluginEnabled(PluginEnableEvent event){if(event.getPlugin().getName().startsWith("Kaleidoscope"))reload();}
    @EventHandler public void pluginDisabled(PluginDisableEvent event){if(event.getPlugin().getName().startsWith("Kaleidoscope"))reload();}
    private void reload(){
        Map<String,Choice> available=new TreeMap<>();
        for(var type:Registry.MOB_EFFECT)if(type.getEffectCategory()==PotionEffectType.Category.BENEFICIAL)available.put(type.getKey().toString(),new Choice(type.getKey().toString(),type));
        for(String id:CEEffectFunctions.beneficialIds())available.putIfAbsent(id,new Choice(id,null));
        positive=List.copyOf(available.values());
    }
    public void consumed(LivingEntity actor, ItemStack food) {
        if (!(actor instanceof Player player) || !SourceItems.id(food).equals(MooncakeBehavior.ITEM)) return;
        if (!MooncakeRules.daytime(MooncakeClock.time(player.getWorld()))) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 200, 0)); return;
        }
        var available=positive;if(available.isEmpty())return;var random=ThreadLocalRandom.current();
        var choice=available.get(random.nextInt(available.size()));String id=choice.id;int duration = 300 + random.nextInt(201);
        PotionEffectType type = choice.vanilla;
        if (type != null) player.addPotionEffect(new PotionEffect(type, duration, 0));
        else if (!CEEffectFunctions.apply(player, id, duration, 0)) plugin.getLogger().warning("Mooncake effect provider became unavailable: " + id);
    }
}
