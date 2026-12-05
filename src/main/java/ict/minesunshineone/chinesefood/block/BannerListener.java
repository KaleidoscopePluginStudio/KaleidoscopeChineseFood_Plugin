package ict.minesunshineone.chinesefood.block;

import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;

public final class BannerListener implements Listener {
    @EventHandler public void quit(org.bukkit.event.player.PlayerQuitEvent event){ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay.quit(event.getPlayer());}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void protect(BlockBreakEvent event){var member=BannerGroups.controller(event.getBlock().getLocation());if(member==null)return;var group=BannerGroups.members(member);if(group.isEmpty()){if(BannerGroups.missingMember(member)!=null)event.setCancelled(true);return;}for(var entry:group)if(!BukkitCraftEngine.instance().antiGriefProvider().test(event.getPlayer(),Flag.BREAK,entry.location())){event.setCancelled(true);return;}}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void drops(BlockBreakEvent event){var member=BannerGroups.controller(event.getBlock().getLocation());if(member!=null)member.drops(event.isDropItems()&&event.getPlayer().getGameMode()!=GameMode.CREATIVE);}
}
