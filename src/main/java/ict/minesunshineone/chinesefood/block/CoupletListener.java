package ict.minesunshineone.chinesefood.block;

import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import net.kaleidoscope.lib.block.StructureAccess;

public final class CoupletListener implements Listener {
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(BlockBreakEvent event) {
        var member = CoupletGroups.controller(event.getBlock().getLocation());
        if (member == null) return;
        var group = CoupletGroups.members(member);
        if (group.isEmpty()) {
            if (CoupletGroups.missingMember(member) != null) event.setCancelled(true);
            return;
        }
        var targets = group.stream().map(entry -> entry.location()).toList();
        if (!StructureAccess.canBreak(event.getPlayer(), targets, BannerGroups::known, (index, live) -> true)
                || !group.equals(CoupletGroups.members(member))) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void drops(BlockBreakEvent event){var member=CoupletGroups.controller(event.getBlock().getLocation());if(member!=null)member.drops(event.isDropItems()&&event.getPlayer().getGameMode()!=GameMode.CREATIVE);}
}
