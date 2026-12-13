package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.BowlStackBehavior;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockAttemptPlaceEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;

public final class BowlStackListener implements Listener {
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void place(CustomBlockAttemptPlaceEvent event) {
        if (!event.customBlock().id().asString().equals(ChineseFoodIds.BOWL_STACK)) return;
        if (!Bukkit.isOwnedByCurrentRegion(event.player()) || !Bukkit.isOwnedByCurrentRegion(event.location())
                || !BukkitCraftEngine.instance().antiGriefProvider().test(event.player(), Flag.PLACE, event.location())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drops(BlockBreakEvent event) {
        var state = CraftEngineBlocks.getCustomBlockState(event.getBlock());
        if (state == null || !state.owner().value().id().asString().equals(ChineseFoodIds.BOWL_STACK)) return;
        var controller = BowlStackBehavior.controller(event.getBlock().getLocation()); if (controller != null) controller.drops(event.isDropItems());
    }
}
