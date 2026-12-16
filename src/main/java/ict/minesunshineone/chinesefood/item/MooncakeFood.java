package ict.minesunshineone.chinesefood.item;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import ict.minesunshineone.chinesefood.block.behavior.MooncakeBehavior;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import ict.minesunshineone.chinesefood.plugin.FestivalSettings;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.effect.EffectCategory;
import net.kaleidoscope.lib.effect.EffectDefinition;
import net.kaleidoscope.lib.effect.EffectService;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.GameplaySettings;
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

    private record Choice(String id, PotionEffectType vanilla) {
        boolean available() {
            if (!GameplaySettings.effectAllowed(id)) return false;
            if (vanilla != null) return true;
            EffectService service = EffectService.instance();
            return service.definition(id) != null && service.isRegistered(id) && service.effectEnabled(id);
        }
    }

    private record Pool(List<Choice> choices, FestivalSettings.Effects settings) { }
    private record Pools(Pool day, Pool night) { }
    private volatile Pools pools;

    public MooncakeFood(KaleidoscopeChineseFoodPlugin plugin) {
        this.plugin = plugin;
        reloadSettings();
    }

    @EventHandler
    public void firstReload(CraftEngineReloadEvent event) {
        // AddonPlugin reloads config on subsequent CE events, but not during initial load.
        if (event.isFirstReload()) reloadSettings();
    }

    @EventHandler
    public void pluginEnabled(PluginEnableEvent event) {
        if (event.getPlugin().getName().startsWith("Kaleidoscope")) {
            reloadSettings();
        }
    }

    @EventHandler
    public void pluginDisabled(PluginDisableEvent event) {
        if (event.getPlugin().getName().startsWith("Kaleidoscope")) {
            reloadSettings();
        }
    }

    public synchronized void reloadSettings() {
        FestivalSettings settings = plugin.festivalSettings();
        Map<String, Choice> positive = new TreeMap<>();
        Map<String, Choice> known = new TreeMap<>();
        for (PotionEffectType type : Registry.EFFECT) {
            String id = type.getKey().toString();
            Choice choice = new Choice(id, type);
            known.put(id, choice);
            if (type.getEffectCategory() == PotionEffectType.Category.BENEFICIAL && !type.isInstant()) {
                positive.put(id, choice);
            }
        }
        EffectService service = EffectService.instance();
        for (EffectCategory category : EffectCategory.values()) {
            for (String id : service.idsByCategory(category)) {
                EffectDefinition definition = service.definition(id);
                if (definition == null) continue;
                Choice choice = new Choice(id, null);
                known.putIfAbsent(id, choice);
                if (category == EffectCategory.BENEFICIAL && !definition.instant()) positive.putIfAbsent(id, choice);
            }
        }
        pools = new Pools(pool(settings.day(), known, positive), pool(settings.night(), known, positive));
    }

    private Pool pool(FestivalSettings.Effects settings, Map<String, Choice> known, Map<String, Choice> positive) {
        Map<String, Choice> selected = new TreeMap<>();
        for (String id : settings.ids()) {
            if (id.equals("*")) selected.putAll(positive);
            else if (known.containsKey(id)) selected.put(id, known.get(id));
            else plugin.getLogger().warning("月饼效果未注册，跳过: " + id);
        }
        return new Pool(List.copyOf(selected.values()), settings);
    }

    public void consumed(LivingEntity actor, ItemStack food) {
        if (!(actor instanceof Player player) || !plugin.features().enabled("food-effects")
                || !ItemPolicy.special(MooncakeBehavior.ITEM) || !GameplaySettings.foodEnabled(MooncakeBehavior.ITEM) || !Items.id(food).equals(MooncakeBehavior.ITEM)) {
            return;
        }
        Pools current = pools;
        Pool pool = MooncakeRules.daytime(MooncakeClock.time(player.getWorld())) ? current.day : current.night;
        Choice choice = choose(pool.choices);
        if (choice == null) return;
        String id = choice.id();
        FestivalSettings.Effects settings = pool.settings;
        int duration = settings.minTicks() + ThreadLocalRandom.current().nextInt(settings.maxTicks() - settings.minTicks() + 1);
        PotionEffectType type = choice.vanilla();
        if (type != null) {
            player.addPotionEffect(new PotionEffect(type, duration, settings.amplifier()));
        } else if (!EffectService.instance().apply(player, id, duration, settings.amplifier()) && !EffectService.instance().isRegistered(id)) {
            this.plugin.getLogger().warning("Mooncake effect provider became unavailable: " + id);
        }
    }

    private static Choice choose(List<Choice> available) {
        if (available.isEmpty()) return null;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Choice first = available.get(random.nextInt(available.size()));
        if (first.available()) return first;
        // Check live policy at consumption, not just on CE reload. Reservoir sampling on a
        // disabled hit keeps the remaining candidates equiprobable without a temporary list.
        Choice selected = null;
        int count = 0;
        for (Choice candidate : available) {
            if (candidate.available() && random.nextInt(++count) == 0) selected = candidate;
        }
        return selected;
    }
}
