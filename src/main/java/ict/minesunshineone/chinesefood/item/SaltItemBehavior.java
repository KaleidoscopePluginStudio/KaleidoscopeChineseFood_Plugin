package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.behavior.SaltBehavior;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.item.behavior.BlockItemBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.*;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.GameMode;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.util.List;

public final class SaltItemBehavior extends BlockItemBehavior {
    private record Placement(BlockPlaceContext context,ItemStack held){}
    private final ThreadLocal<Placement> active=new ThreadLocal<>();
    private static final class Rejected extends RuntimeException{}
    public SaltItemBehavior(){super(Key.of(SaltBehavior.ID));}
    @Override public InteractionResult useOnBlock(UseOnContext context){
        if(context.getPlayer()==null||!Bukkit.isOwnedByCurrentRegion((Player)context.getPlayer().platformPlayer()))return InteractionResult.FAIL;
        for(var pos:new net.momirealms.craftengine.core.world.BlockPos[]{context.getClickedPos(),context.getClickedPos().relative(context.getClickedFace())})
            if(!Bukkit.isOwnedByCurrentRegion(new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z())))return InteractionResult.FAIL;
        return super.useOnBlock(context);
    }
    @Override public InteractionResult place(BlockPlaceContext context){
        var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        if(!Bukkit.isOwnedByCurrentRegion(at)||context.getPlayer()==null)return InteractionResult.FAIL;
        var actor=(Player)context.getPlayer().platformPlayer();if(!Bukkit.isOwnedByCurrentRegion(actor)||actor.getWorld()!=at.getWorld()||actor.getGameMode()==GameMode.SPECTATOR||!actor.isValid()||actor.isDead()||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.PLACE,at))return InteractionResult.FAIL;
        var previous=active.get();active.set(new Placement(context,ItemStackUtils.getBukkitStack(context.getItem()).clone()));
        try{return super.place(context);}catch(Rejected rejected){return InteractionResult.FAIL;}finally{if(previous==null)active.remove();else active.set(previous);}
    }
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state,Item item){return state;}
    @Override protected boolean placeBlock(Location at,ImmutableBlockState state,List<BlockState> revert){
        var placement=active.get();if(placement==null)throw new IllegalStateException("Salt placement context missing");
        var context=placement.context();var actor=(Player)context.getPlayer().platformPlayer();var slot=context.getHand()==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!Bukkit.isOwnedByCurrentRegion(at)||actor.getWorld()!=at.getWorld()||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR
            ||!context.getLevel().getBlock(context.getClickedPos()).canBeReplaced(context)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.PLACE,at)
            ||!actor.getInventory().getItem(slot).equals(placement.held())||!context.getItem().id().asString().equals(SaltBehavior.ITEM))throw new Rejected();
        try{if(!super.placeBlock(at,state,revert))throw new Rejected();return true;}
        catch(RuntimeException failure){if(CraftEngineBlocks.getCustomBlockState(at.getBlock())==state)for(var old:revert)old.update(true,false);throw failure;}
    }
}
