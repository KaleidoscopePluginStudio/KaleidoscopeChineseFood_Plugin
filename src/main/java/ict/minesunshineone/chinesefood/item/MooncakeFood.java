package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.behavior.MooncakeBehavior;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.effect.EffectCategory;
import net.kaleidoscope.lib.effect.EffectDefinition;
import net.kaleidoscope.lib.effect.EffectService;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import org.bukkit.Registry;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class MooncakeFood implements Listener {
    private final KaleidoscopeChineseFoodPlugin plugin;

    private record Choice(String id, PotionEffectType vanilla) { }

    private volatile List<Choice> positive = List.of();

    public MooncakeFood(KaleidoscopeChineseFoodPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    @EventHandler
    public void reload(CraftEngineReloadEvent event) {
        reload();
    }

    @EventHandler
    public void pluginEnabled(PluginEnableEvent event) {
        if (event.getPlugin().getName().startsWith("Kaleidoscope")) {
            reload();
        }
    }

    @EventHandler
    public void pluginDisabled(PluginDisableEvent event) {
        if (event.getPlugin().getName().startsWith("Kaleidoscope")) {
            reload();
        }
    }

    private void reload() {
        Map<String, Choice> available = new TreeMap<>();
        for (PotionEffectType type : Registry.EFFECT) {
            if (type.getEffectCategory() == PotionEffectType.Category.BENEFICIAL && !type.isInstant()) {
                available.put(type.getKey().toString(), new Choice(type.getKey().toString(), type));
            }
        }
        for (String id : EffectService.instance().idsByCategory(EffectCategory.BENEFICIAL)) {
            EffectDefinition definition = EffectService.instance().definition(id);
            if (definition != null && !definition.instant()) {
                available.putIfAbsent(id, new Choice(id, null));
            }
        }
        this.positive = List.copyOf(available.values());
    }

    public void consumed(LivingEntity actor, ItemStack food) {
        if (!(actor instanceof Player player) || !Items.id(food).equals(MooncakeBehavior.ITEM)) {
            return;
        }
        if (!MooncakeRules.daytime(MooncakeClock.time(player.getWorld()))) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 200, 0));
            return;
        }
        List<Choice> available = this.positive;
        if (available.isEmpty()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Choice choice = available.get(random.nextInt(available.size()));
        String id = choice.id();
        int duration = 300 + random.nextInt(201);
        PotionEffectType type = choice.vanilla();
        if (type != null) {
            player.addPotionEffect(new PotionEffect(type, duration, 0));
        } else if (!EffectService.instance().apply(player, id, duration, 0)) {
            this.plugin.getLogger().warning("Mooncake effect provider became unavailable: " + id);
        }
    }
}
