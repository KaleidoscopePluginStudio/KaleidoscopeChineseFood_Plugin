package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.entity.*;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class KongmingLanternBehavior extends BukkitBlockBehavior {
    private final JavaPlugin plugin;private final KongmingLanterns lanterns;
    public KongmingLanternBehavior(BlockDefinition block,JavaPlugin plugin,KongmingLanterns lanterns){super(block);this.plugin=plugin;this.lanterns=lanterns;}
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){
        if(!plugin.isEnabled()||context.getPlayer()==null)return InteractionResult.FAIL;var actor=(Player)context.getPlayer().platformPlayer();var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        if(!KongmingLanterns.known(at)||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR||actor.getWorld()!=at.getWorld()||actor.getLocation().distanceSquared(at.clone().add(.5,.5,.5))>64)return InteractionResult.FAIL;
        var slot=context.getHand()==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;var held=actor.getInventory().getItem(slot).clone();if(held.getType()!=Material.FLINT_AND_STEEL)return InteractionResult.PASS;
        if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,at)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.BREAK,at))return InteractionResult.FAIL;
        var lantern=lanterns.spawn(at.clone().add(.5,.5,.5),new Vector(),actor.getUniqueId());if(lantern==null)return InteractionResult.FAIL;
        if(!plugin.isEnabled()||!KongmingLanterns.known(at)||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getWorld()!=at.getWorld()||!actor.getInventory().getItem(slot).equals(held)||CraftEngineBlocks.getCustomBlockState(at.getBlock())!=state||!LanternNative.remove(at)){lantern.remove();return InteractionResult.FAIL;}
        if(actor.getGameMode()!=GameMode.CREATIVE)actor.damageItemStack(slot,1);LanternNative.launchSound(at);return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
