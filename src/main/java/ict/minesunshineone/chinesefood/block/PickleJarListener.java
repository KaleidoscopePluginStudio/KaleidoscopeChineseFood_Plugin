package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.entity.PickleJarController;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockAttemptPlaceEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;

public final class PickleJarListener implements Listener {
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void place(CustomBlockAttemptPlaceEvent event) {
        if (!event.customBlock().id().asString().equals(ChineseFoodIds.PICKLE_JAR)) return;
        if (!Bukkit.isOwnedByCurrentRegion(event.player()) || !Bukkit.isOwnedByCurrentRegion(event.location())
                || !BukkitCraftEngine.instance().antiGriefProvider().test(event.player(), Flag.PLACE, event.location())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void drops(BlockBreakEvent event) {
        var block = event.getBlock(); var state = CraftEngineBlocks.getCustomBlockState(block);
        if (state == null || !state.owner().value().id().asString().equals(ChineseFoodIds.PICKLE_JAR)) return;
        var entity = BukkitAdaptor.adapt(block.getWorld()).storageWorld().getBlockEntityAtIfLoaded(new BlockPos(block.getX(), block.getY(), block.getZ()));
        var controller = entity == null ? null : entity.controller.get(PickleJarController.class, 0);
        if (controller != null) controller.suppressDrops(!event.isDropItems());
    }
}
