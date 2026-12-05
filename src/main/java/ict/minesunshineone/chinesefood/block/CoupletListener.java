package ict.minesunshineone.chinesefood.block;

import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;

public final class CoupletListener implements Listener {
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void protect(BlockBreakEvent event){var member=CoupletGroups.controller(event.getBlock().getLocation());if(member==null)return;for(var entry:CoupletGroups.members(member))if(!BukkitCraftEngine.instance().antiGriefProvider().test(event.getPlayer(),Flag.BREAK,entry.location())){event.setCancelled(true);return;}}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void drops(BlockBreakEvent event){var member=CoupletGroups.controller(event.getBlock().getLocation());if(member!=null)member.drops(event.isDropItems()&&event.getPlayer().getGameMode()!=GameMode.CREATIVE);}
}
