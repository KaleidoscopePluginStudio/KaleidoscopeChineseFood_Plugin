package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.addons.util.SourceItems;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;

public final class MooncakeMold implements Listener {
    public static final String MOLD = "kaleidoscope_chinesefood:mooncake_mold", DOUGH = "kaleidoscopecookery:stuffed_dough_food", OUTPUT = "kaleidoscope_chinesefood:raw_mooncake";
    private ItemStack dough(Player player, EquipmentSlot hand) { return player.getInventory().getItem(hand == EquipmentSlot.HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND); }
    private boolean ready(Player player, EquipmentSlot hand) {
        return Bukkit.isOwnedByCurrentRegion(player) && player.getGameMode() != GameMode.SPECTATOR && SourceItems.id(dough(player, hand)).equals(DOUGH);
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void use(PlayerInteractEvent event) {
        if (event.getHand() == null || event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK
                || !SourceItems.id(event.getItem()).equals(MOLD)) return;
        if (!ready(event.getPlayer(), event.getHand())) event.setUseItemInHand(Event.Result.DENY);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        if (!SourceItems.id(item).equals(MOLD)) return;
        if (!ready(event.getPlayer(), event.getHand())) {
            event.setCancelled(true);
            return;
        }
        // The client predicts consuming the carrier. The native finish returns the same stack,
        // so request the normal replacement-slot sync without changing the mold or committing twice.
        if (event.getReplacement() == null) event.setReplacement(item.clone());
    }
    /** Return true for the tool even when it cannot craft: the original never consumes the mold. */
    public boolean finish(LivingEntity actor, ItemStack used) {
        if (!SourceItems.id(used).equals(MOLD)) return false;
        if (!(actor instanceof Player player) || !Bukkit.isOwnedByCurrentRegion(player)) return true;
        EquipmentSlot hand = player.getActiveItemHand();
        if (!ready(player, hand) || !SourceItems.id(player.getInventory().getItem(hand)).equals(MOLD)) return true;
        ItemStack output = SourceItems.create(OUTPUT, 1);
        if (output == null) { player.sendActionBar(net.kyori.adventure.text.Component.text("生月饼尚未由 CraftEngine 加载，材料已保留")); return true; }
        // Upstream consumes the dough in creative too; it never copies dough metadata into the raw mooncake.
        dough(player, hand).subtract(1);
        player.getInventory().addItem(output).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 1, 1.2f);
        return true;
    }
}
