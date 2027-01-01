package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.*;
import ict.minesunshineone.chinesefood.block.entity.CoupletController;
import ict.minesunshineone.chinesefood.item.CoupletItemBehavior;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.block.behavior.WaterloggedBlockBehavior;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.proxy.minecraft.world.level.*;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

public final class CoupletBehavior extends WaterloggedBlockBehavior implements EntityBlock {
    private final JavaPlugin plugin;private final FuUpdates updates;
    @SuppressWarnings("unchecked")
    public CoupletBehavior(BlockDefinition block,JavaPlugin plugin,FuUpdates updates){
        super(block,(Property<Boolean>)block.getProperty("waterlogged"));this.plugin=plugin;this.updates=updates;
    }
    @Override public void initControllerId(int id){}
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity){return new CoupletController(entity,plugin);}
    private Location at(Object level,Object pos){var point=LocationUtils.fromBlockPos(pos);return new Location(LevelProxy.INSTANCE.getWorld(level),point.x(),point.y(),point.z());}
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state){var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());var against=CoupletGroups.controller(BannerGroups.offset(at,context.getClickedFace().opposite(),1));var facing=against==null?context.getClickedFace():against.facing();if(facing.axis()==Direction.Axis.Y||!BannerGroups.known(at)||!BannerGroups.supports(at,facing)||CoupletGroups.plan(at,facing)==null)return null;return state.with(state.<Direction>getProperty("facing"),facing).with(state.<String>getProperty("part"),"lower").with(state.<Boolean>getProperty("waterlogged"),CoupletItemBehavior.sourceWater(at));}
    @Override public boolean canSurvive(Object block,Object[] args){var state=BlockStateUtils.getNullableCustomBlockState(args[0]);return state!=null&&BannerGroups.supports(at(args[1],args[2]),state.get(state.<Direction>getProperty("facing")));}
    @Override public void placeMultiState(Object block,Object[] args){CoupletItemBehavior.finish(at(args[0],args[1]));}
    @Override public Object updateShape(Object block,Object[] args){var original=super.updateShape(block,args);var state=BlockStateUtils.getNullableCustomBlockState(args[0]);if(state==null)return original;var facing=state.get(state.<Direction>getProperty("facing"));if(DirectionUtils.fromNMSDirection(args[updateShape$direction])==facing.opposite())refresh(at(args[updateShape$level],args[updateShape$blockPos]),state);return original;}
    public void refresh(Location location,ImmutableBlockState state){var facing=state.get(state.<Direction>getProperty("facing"));var wall=BannerGroups.offset(location,facing.opposite(),1);if(!BannerGroups.known(wall)){updates.defer(location,wall);return;}updates.forget(location);if(!BannerGroups.supports(location,facing))LevelAccessorProxy.INSTANCE.scheduleTick$0(BukkitAdaptor.adapt(location.getWorld()).minecraftWorld(),LocationUtils.toBlockPos(new net.momirealms.craftengine.core.world.BlockPos(location.getBlockX(),location.getBlockY(),location.getBlockZ())),BlockStateUtils.getBlockOwner(state.customBlockState().minecraftState()),1);}
    @Override public void tick(Object block,Object[] args){var current=CoupletGroups.controller(at(args[1],args[2]));if(current==null)return;var wall=BannerGroups.offset(current.location(),current.facing().opposite(),1);if(!BannerGroups.known(wall)){updates.defer(current.location(),wall);return;}var missing=CoupletGroups.missingMember(current);if(missing!=null){updates.defer(current.location(),missing);return;}if(!BannerGroups.supports(current.location(),current.facing()))CoupletGroups.detach(current,true,true);}
    @Override public void affectNeighborsAfterRemoval(Object block,Object[] args){
        if(LevelProxy.CLASS.isInstance(args[1])){
            var loc=at(args[1],args[2]);
            updates.forget(loc);
            var oldState=BlockStateUtils.getNullableCustomBlockState(args[0]);
            if(CoupletGroups.couplet(oldState))CoupletGroups.onMemberRemoved(loc,oldState.get(oldState.<Direction>getProperty("facing")));
        }
    }
    @Override public Object playerWillDestroy(Object block,Object[] args){var member=CoupletGroups.controller(at(args[0],args[1]));var actor=EntityProxy.INSTANCE.getBukkitEntity(args[3]);if(member!=null&&actor instanceof Player player)CoupletGroups.detach(member,member.dropAllowed()&&player.getGameMode()!=GameMode.CREATIVE,false);return args[2];}
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){if(!plugin.isEnabled()||context.getPlayer()==null)return InteractionResult.FAIL;var pos=context.getClickedPos();var member=CoupletGroups.controller(new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z()));if(member==null)return InteractionResult.FAIL;var group=CoupletGroups.members(member);if(group.isEmpty())return InteractionResult.FAIL;var owner=group.getFirst();var actor=(Player)context.getPlayer().platformPlayer();if(!CoupletGroups.allowed(actor,owner))return InteractionResult.FAIL;
        var slot=context.getHand()==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;var held=actor.getInventory().getItem(slot);String id=Items.id(held);if(id.equals("minecraft:glow_ink_sac")||id.equals("minecraft:ink_sac")){boolean glow=id.equals("minecraft:glow_ink_sac");if(owner.glowing()==glow)return InteractionResult.PASS;owner.content(owner.text(),glow);if(actor.getGameMode()!=GameMode.CREATIVE)held.subtract(1);actor.getWorld().playSound(owner.location(),glow?Sound.ITEM_GLOW_INK_SAC_USE:Sound.ITEM_INK_SAC_USE,SoundCategory.BLOCKS,1,1);}else owner.edit(actor, id.equals("minecraft:feather"));return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
