package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructureAccess;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;

public final class FreezerListener implements Listener {
    private FreezerController viewed(Player player) {
        var holder = player.getOpenInventory().getTopInventory().getHolder(false);
        return holder instanceof FreezerController controller ? controller : null;
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(BlockBreakEvent event) {
        var block = event.getBlock(); var state = CraftEngineBlocks.getCustomBlockState(block); if (!FreezerStructure.freezer(state)) return;
        var other = FreezerStructure.other(block.getLocation(), state);
        if (!StructureAccess.canBreak(event.getPlayer(), java.util.List.of(block.getLocation(), other),
                BlockControllers::owned, (index, live) -> index == 1)) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drops(BlockBreakEvent event) {
        var block = event.getBlock(); var state = CraftEngineBlocks.getCustomBlockState(block); if (!FreezerStructure.freezer(state)) return;
        for (var location : new Location[]{block.getLocation(), FreezerStructure.other(block.getLocation(), state)}) {
            if (!BlockControllers.owned(location)) continue;
            var controller = FreezerStructure.controller(location);
            if (controller != null) {
                controller.dropPolicy(event.isDropItems(), event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE
                        && BlockStateUtils.isCorrectTool(state, ItemStackUtils.wrap(event.getPlayer().getInventory().getItemInMainHand())));
            }
        }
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
