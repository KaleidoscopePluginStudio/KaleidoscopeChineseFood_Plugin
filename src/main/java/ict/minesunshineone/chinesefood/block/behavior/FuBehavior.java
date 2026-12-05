package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.*;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.block.behavior.WaterloggedBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.*;
import net.momirealms.craftengine.proxy.minecraft.core.BlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.SupportTypeProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class FuBehavior extends WaterloggedBlockBehavior {
    public static final String ID="kaleidoscope_chinesefood:fu_character";
    private final FuUpdates updates;
    @SuppressWarnings("unchecked") public FuBehavior(BlockDefinition block,FuUpdates updates){super(block,(Property<Boolean>)block.getProperty("waterlogged"));this.updates=updates;}
    public static FuBehavior from(ImmutableBlockState state){return state==null?null:state.behavior().getFirst(FuBehavior.class);}
    @Override public Object rotate(Object block,Object[] args){var state=BlockStateUtils.getNullableCustomBlockState(args[0]);return from(state)==this?state.with(state.<Direction>getProperty("facing"),RotationUtils.fromNMSRotation(args[1]).rotate(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];}
    @Override public Object mirror(Object block,Object[] args){var state=BlockStateUtils.getNullableCustomBlockState(args[0]);return from(state)==this?state.with(state.<Direction>getProperty("facing"),net.momirealms.craftengine.core.util.Mirror.values()[((Enum<?>)args[1]).ordinal()].mirror(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];}
    private static Location at(Object level,Object pos){var p=LocationUtils.fromBlockPos(pos);return new Location(LevelProxy.INSTANCE.getWorld(level),p.x(),p.y(),p.z());}
    private static Location backing(Location at,ImmutableBlockState state){var facing=state.get(state.<Direction>getProperty("facing")).opposite();return at.clone().add(facing.stepX(),facing.stepY(),facing.stepZ());}
    private static Object raw(Location at){return BlockGetterProxy.INSTANCE.getBlockState(BukkitAdaptor.adapt(at.getWorld()).minecraftWorld(),LocationUtils.toBlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ()));}
    private ImmutableBlockState modeled(ImmutableBlockState state,Object support){
        String mode=FuDoorAccess.model(state.get(state.<Direction>getProperty("facing")),support);
        return state.with(state.<String>getProperty("fu_state"),mode);
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state){
        if(!context.getClickedFace().axis().isHorizontal())return null;
        var pos=context.getClickedPos();var place=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        state=state.with(state.<Direction>getProperty("facing"),context.getClickedFace());var support=backing(place,state);
        if(!FuUpdates.known(place)||!FuUpdates.known(support))return null;
        return modeled(super.updateStateForPlacement(context,state),raw(support));
    }
    @Override public boolean canSurvive(Object block,Object[] args){
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);if(from(state)!=this)return false;
        if(LevelProxy.CLASS.isInstance(args[1])){var place=at(args[1],args[2]);var support=backing(place,state);if(!FuUpdates.known(place))return true;if(!FuUpdates.known(support)){updates.defer(place,support);return true;}}
        Object supportPos=BlockPosProxy.INSTANCE.relative(args[2],DirectionUtils.toNMSDirection(state.get(state.<Direction>getProperty("facing")).opposite()));
        var supportState=BlockGetterProxy.INSTANCE.getBlockState(args[1],supportPos);return FuDoorAccess.kind(supportState)!=0||BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isFaceSturdy(supportState,args[1],supportPos,DirectionUtils.toNMSDirection(state.get(state.<Direction>getProperty("facing"))),SupportTypeProxy.FULL);
    }
    @Override public Object updateShape(Object block,Object[] args){
        var original=super.updateShape(block,args);var state=BlockStateUtils.getNullableCustomBlockState(args[0]);if(from(state)!=this)return original;
        if(DirectionUtils.fromNMSDirection(args[updateShape$direction])!=state.get(state.<Direction>getProperty("facing")).opposite())return original;
        if(!LevelProxy.CLASS.isInstance(args[updateShape$level])){
            Object supportPos=BlockPosProxy.INSTANCE.relative(args[updateShape$blockPos],DirectionUtils.toNMSDirection(state.get(state.<Direction>getProperty("facing")).opposite()));var support=BlockGetterProxy.INSTANCE.getBlockState(args[updateShape$level],supportPos);
            return BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(support)?BlockStateUtils.blockDataToBlockState(Material.AIR.createBlockData()):modeled(state,support).customBlockState().minecraftState();
        }
        var place=at(args[updateShape$level],args[updateShape$blockPos]);var support=backing(place,state);
        if(!FuUpdates.known(place)||!FuUpdates.known(support)){updates.defer(place,support);return original;}
        var raw=raw(support);if(BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(raw)){updates.forget(place);return BlockStateUtils.blockDataToBlockState(Material.AIR.createBlockData());}
        return modeled(state,raw).customBlockState().minecraftState();
    }
    @Override public void affectNeighborsAfterRemoval(Object block,Object[] args){if(LevelProxy.CLASS.isInstance(args[1]))updates.forget(at(args[1],args[2]));}
    public void refresh(Location place,ImmutableBlockState state){
        if(from(state)!=this||!FuUpdates.known(place)||CraftEngineBlocks.getCustomBlockState(place.getBlock())!=state)return;
        var support=backing(place,state);if(!FuUpdates.known(support)){updates.defer(place,support);return;}updates.forget(place);
        var raw=raw(support);if(BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(raw)){LevelWriterProxy.INSTANCE.destroyBlock(BukkitAdaptor.adapt(place.getWorld()).minecraftWorld(),LocationUtils.toBlockPos(place.getBlockX(),place.getBlockY(),place.getBlockZ()),true);return;}
        var next=modeled(state,raw);if(next!=state)CraftEngineBlocks.place(place,next,false);
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context,ImmutableBlockState state){return true;}
    private boolean ready(Player actor,Location place,Location before,ImmutableBlockState state){return Bukkit.isOwnedByCurrentRegion(actor)&&FuUpdates.known(place)&&actor.isValid()&&!actor.isDead()&&actor.getGameMode()!=GameMode.SPECTATOR&&actor.getWorld()==place.getWorld()&&actor.getLocation().distanceSquared(before)==0&&CraftEngineBlocks.getCustomBlockState(place.getBlock())==state;}
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){
        if(context.getPlayer()==null)return InteractionResult.PASS;var actor=(Player)context.getPlayer().platformPlayer();var p=context.getClickedPos();var place=new Location((World)context.getLevel().platformWorld(),p.x(),p.y(),p.z());
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!FuUpdates.known(place))return InteractionResult.FAIL;
        var support=backing(place,state);if(!FuUpdates.known(support)){updates.defer(place,support);return InteractionResult.FAIL;}
        var supportState=raw(support);if(!FuDoorAccess.handOpenable(supportState))return InteractionResult.PASS;
        var before=actor.getLocation();if(!ready(actor,place,before,state)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,place)||!ready(actor,place,before,state)
            ||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,support)||!ready(actor,place,before,state)||raw(support)!=supportState)return InteractionResult.FAIL;
        var slot=context.getHand()==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;var held=actor.getInventory().getItem(slot).clone();
        var event=new PlayerInteractEvent(actor,Action.RIGHT_CLICK_BLOCK,held,support.getBlock(),DirectionUtils.toBlockFace(state.get(state.<Direction>getProperty("facing"))),slot);
        var player=BukkitAdaptor.adapt(actor);boolean simulating=player!=null&&player.isSimulatingInteraction();if(player!=null)player.setIsSimulatingInteraction(true);
        try{event.callEvent();}finally{if(player!=null)player.setIsSimulatingInteraction(simulating);}
        if(event.useInteractedBlock()==Event.Result.DENY||!ready(actor,place,before,state)||!FuUpdates.known(support)||raw(support)!=supportState||!held.equals(actor.getInventory().getItem(slot)))return InteractionResult.FAIL;
        var forwarded=new UseOnContext(context.getPlayer(),context.getHand(),new net.momirealms.craftengine.core.world.BlockHitResult(new net.momirealms.craftengine.core.world.Vec3d(support.getX()+.5,support.getY()+.5,support.getZ()+.5),state.get(state.<Direction>getProperty("facing")),new net.momirealms.craftengine.core.world.BlockPos(support.getBlockX(),support.getBlockY(),support.getBlockZ()),false));
        var result=FuDoorAccess.toggle(forwarded,supportState);
        var current=CraftEngineBlocks.getCustomBlockState(place.getBlock());if(from(current)==this)refresh(place,current);
        if(Bukkit.isOwnedByCurrentRegion(actor)&&actor.isValid()&&!actor.isDead()){if(slot==EquipmentSlot.HAND)actor.swingMainHand();else actor.swingOffHand();}
        return result;
    }
    @Override public InteractionResult useWithoutItem(UseOnContext context,ImmutableBlockState state){return useOnBlock(context,state);}
}
