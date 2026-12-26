package ict.minesunshineone.chinesefood.block.behavior;

import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Mirror;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

public final class BambooEggBehavior extends BukkitBlockBehavior {
    public static final String ID="kaleidoscope_chinesefood:bamboo_steamed_egg";
    public BambooEggBehavior(BlockDefinition block) { super(block); }
    public static BambooEggBehavior from(ImmutableBlockState state) { return state==null?null:state.behavior().getFirst(BambooEggBehavior.class); }
    public static boolean known(Location at) { return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at); }
    @Override public Object rotate(Object block,Object[] args) {
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);
        return from(state)==this?state.with(state.<Direction>getProperty("facing"),RotationUtils.fromNMSRotation(args[1]).rotate(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];
    }
    @Override public Object mirror(Object block,Object[] args) {
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);
        return from(state)==this?state.with(state.<Direction>getProperty("facing"),Mirror.values()[((Enum<?>)args[1]).ordinal()].mirror(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state) {
        // StackableFoodBlock inherits Block's default placement: always north, one serving.
        return state.with(state.<Integer>getProperty("count"),1).with(state.<Direction>getProperty("facing"),Direction.NORTH);
    }
    private boolean ready(Player actor,Location at,ImmutableBlockState state,ItemStack held,Location before) {
        return Bukkit.isOwnedByCurrentRegion(actor)&&known(at)&&actor.isValid()&&!actor.isDead()&&actor.getGameMode()!=GameMode.SPECTATOR
            &&actor.getWorld()==at.getWorld()&&actor.getLocation().distanceSquared(before)==0&&actor.getInventory().getItemInMainHand().equals(held)
            &&CraftEngineBlocks.getCustomBlockState(at.getBlock())==state;
    }
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state) {
        if(context.getPlayer()==null||context.getHand()!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        var actor=(Player)context.getPlayer().platformPlayer();if(!Bukkit.isOwnedByCurrentRegion(actor))return InteractionResult.FAIL;
        var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        var held=actor.getInventory().getItemInMainHand().clone();boolean take=held.isEmpty();var count=state.<Integer>getProperty("count");int current=state.get(count);
        if(!take&&(!Items.id(held).equals(ID)||current==4))return InteractionResult.PASS;
        var before=actor.getLocation();
        if(!ready(actor,at,state,held,before)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,at)||!ready(actor,at,state,held,before))return InteractionResult.FAIL;
        if(take&&(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.BREAK,at)||!ready(actor,at,state,held,before)))return InteractionResult.FAIL;
        var give=take?Items.create(ID,1):null;if(take&&give==null)return InteractionResult.FAIL;
        var next=take&&current==1?null:state.with(count,current+(take?-1:1));
        boolean giveDrop=take;
        if(next==null){
            var event=new BlockBreakEvent(at.getBlock(),actor);event.callEvent();
            if(event.isCancelled()||!ready(actor,at,state,held,before))return InteractionResult.FAIL;
            giveDrop=event.isDropItems()&&actor.getGameMode()!=GameMode.CREATIVE;
        }
        if(!(next==null?CraftEngineBlocks.remove(at.getBlock()):CraftEngineBlocks.place(at,next,false)))return InteractionResult.FAIL;
        if(next==null)at.getWorld().sendGameEvent(actor,GameEvent.BLOCK_DESTROY,at.toVector());
        if(take){
            if(giveDrop)actor.getInventory().addItem(give).values().forEach(left->actor.getWorld().dropItem(actor.getLocation(),left));
        }else{
            if(actor.getGameMode()!=GameMode.CREATIVE)context.getItem().shrink(1);
            at.getWorld().playSound(at,Sound.BLOCK_WOOD_PLACE,SoundCategory.BLOCKS,1,.8f);
        }
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
    @Override public InteractionResult useWithoutItem(UseOnContext context,ImmutableBlockState state) { return useOnBlock(context,state); }
}
