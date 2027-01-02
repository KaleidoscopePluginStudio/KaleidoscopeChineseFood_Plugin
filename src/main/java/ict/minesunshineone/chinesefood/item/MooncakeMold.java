package ict.minesunshineone.chinesefood.item;

import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class MooncakeMold implements Listener {
    public static final String RECIPE = "kaleidoscope_chinesefood:mooncake_mold_shaping";
    public static final String MOLD = "kaleidoscope_chinesefood:mooncake_mold";
    public static final String DOUGH = "kaleidoscopecookery:stuffed_dough_food";
    public static final String OUTPUT = "kaleidoscope_chinesefood:raw_mooncake";

    private ItemStack dough(Player player, EquipmentSlot hand) {
        return player.getInventory().getItem(hand == EquipmentSlot.HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND);
    }

    public static boolean allowed() { return CraftingPolicy.allowed(RECIPE, OUTPUT); }

    private boolean ready(Player player, EquipmentSlot hand) {
        return allowed() && Bukkit.isOwnedByCurrentRegion(player)
                && player.getGameMode() != GameMode.SPECTATOR
                && Items.id(dough(player, hand)).equals(DOUGH);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void use(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (event.getHand() == null
                || item == null || item.isEmpty() || !item.hasItemMeta()
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !Items.id(item).equals(MOLD)) {
            return;
        }
        if (!ready(event.getPlayer(), event.getHand())) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        if (!Items.id(item).equals(MOLD)) {
            return;
        }
        if (!ready(event.getPlayer(), event.getHand())) {
            event.setCancelled(true);
            return;
        }
        if (event.getReplacement() == null) {
            event.setReplacement(item.clone());
        }
    }

    /**
     * Replacement hook registered on {@link net.kaleidoscope.lib.consumption.ConsumptionService}:
     * returns the original mold stack so vanilla never consumes it, while crafting raw mooncake when ready.
     */
    public ItemStack replace(LivingEntity actor, ItemStack used) {
        if (!Items.id(used).equals(MOLD)) {
            return null;
        }
        if (!(actor instanceof Player player) || !Bukkit.isOwnedByCurrentRegion(player)) {
            return used;
        }
        EquipmentSlot hand = player.getActiveItemHand();
        if (!ready(player, hand) || !Items.id(player.getInventory().getItem(hand)).equals(MOLD)) {
            return used;
        }
        ItemStack output = Items.create(OUTPUT, 1);
        if (output == null) {
            player.sendActionBar(Component.text("生月饼尚未由 CraftEngine 加载，材料已保留"));
            return used;
        }
        if (!allowed()) return used;
        if (player.getGameMode() != GameMode.CREATIVE) {
            dough(player, hand).subtract(1);
        }
        player.getInventory().addItem(output).values()
                .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 1.0f, 1.2f);
        return used;
    }
}
