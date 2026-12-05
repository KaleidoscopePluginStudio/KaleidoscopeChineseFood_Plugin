package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;

public final class BambooTableListener implements Listener {
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(BlockBreakEvent event) {
        var location = event.getBlock().getLocation(); var state = CraftEngineBlocks.getCustomBlockState(event.getBlock());
        if (!BambooTableStructure.table(state)) return;
        var anchor = BambooTableStructure.anchor(location, state);
        for (String part : BambooTableRules.PARTS) {
            if (!org.bukkit.Bukkit.isOwnedByCurrentRegion(event.getPlayer()) || event.getPlayer().getWorld() != location.getWorld()) { event.setCancelled(true); return; }
            var target = BambooTableStructure.part(anchor, state, part);
            if (!BambooTableStructure.known(target) || BambooTableStructure.matches(state, CraftEngineBlocks.getCustomBlockState(target.getBlock()), part)
                    && !BukkitCraftEngine.instance().antiGriefProvider().test(event.getPlayer(), Flag.BREAK, target)) { event.setCancelled(true); return; }
        }
    }
}
