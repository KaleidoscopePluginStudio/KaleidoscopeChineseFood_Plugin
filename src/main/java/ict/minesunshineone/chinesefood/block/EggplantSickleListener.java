package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.EggplantBehavior;
import net.kaleidoscope.cookery.api.event.SickleHarvestEvent;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import org.bukkit.Bukkit;
import org.bukkit.event.*;
import org.bukkit.inventory.EquipmentSlot;

/** Loaded only when the optional Kitchen plugin is enabled. */
public final class EggplantSickleListener implements Listener {
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void harvest(SickleHarvestEvent event){
        var at=event.block().getLocation();if(!Bukkit.isOwnedByCurrentRegion(at)||!Bukkit.isOwnedByCurrentRegion(event.player()))return;
        var state=CraftEngineBlocks.getCustomBlockState(event.block());var behavior=EggplantBehavior.from(state);if(behavior==null)return;
        event.setCancelled(true);event.setCostDurability(behavior.harvest(event.player(),at,state,true,EquipmentSlot.HAND));
    }
}
