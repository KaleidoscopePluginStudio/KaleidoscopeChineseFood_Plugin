package ict.minesunshineone.chinesefood.block;

import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import net.kaleidoscope.lib.block.StructureAccess;

public final class BannerListener implements Listener {
    @EventHandler public void quit(org.bukkit.event.player.PlayerQuitEvent event){ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay.quit(event.getPlayer());}
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(BlockBreakEvent event) {
        var member = BannerGroups.controller(event.getBlock().getLocation());
        if (member == null) return;
        var group = BannerGroups.members(member);
        if (group.isEmpty()) {
            if (BannerGroups.missingMember(member) != null) event.setCancelled(true);
            return;
        }
        var targets = group.stream().map(entry -> entry.location()).toList();
        if (!StructureAccess.canBreak(event.getPlayer(), targets, BannerGroups::known, (index, live) -> true)
                || !group.equals(BannerGroups.members(member))) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void drops(BlockBreakEvent event){var member=BannerGroups.controller(event.getBlock().getLocation());if(member!=null)member.drops(event.isDropItems()&&event.getPlayer().getGameMode()!=GameMode.CREATIVE);}
}
