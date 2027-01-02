package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class FreezerListener implements Listener {
    private FreezerController viewed(Player player) {
        var holder = player.getOpenInventory().getTopInventory().getHolder(false);
        return holder instanceof FreezerController controller ? controller : null;
    }
    private boolean allowed(Player player, FreezerController controller) {
        return controller.accessible(player) && player.getGameMode() != GameMode.SPECTATOR
                && BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.OPEN_CONTAINER, controller.location());
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void click(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !(event.getView().getTopInventory().getHolder(false) instanceof FreezerController controller)) return;
        if (!allowed(player, controller)) {
            event.setCancelled(true);
            player.getScheduler().run(BukkitCraftEngine.instance().javaPlugin(), task -> {
                if (viewed(player) == controller) player.closeInventory();
            }, null);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void drag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !(event.getView().getTopInventory().getHolder(false) instanceof FreezerController controller)) return;
        if (!allowed(player, controller)) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void move(PlayerMoveEvent event) {
        if (FreezerController.openFreezerCount() == 0 || !event.hasChangedBlock()) return;
        var controller = viewed(event.getPlayer()); if (controller != null && !controller.reachable(event.getTo())) event.getPlayer().closeInventory();
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) { if (FreezerController.openFreezerCount() == 0) return; if (viewed(event.getPlayer()) != null) event.getPlayer().closeInventory(); }
    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent event) { if (FreezerController.openFreezerCount() == 0) return; if (viewed(event.getPlayer()) != null) event.getPlayer().closeInventory(); }
}
