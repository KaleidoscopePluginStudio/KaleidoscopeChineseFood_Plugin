package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.*;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.PrioritizedFallOnHandler;
import net.momirealms.craftengine.core.entity.player.*;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.VersionHelper;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.BlocksProxy;
import org.bukkit.*;

public final class StrawBedBehavior extends BukkitBlockBehavior implements PrioritizedFallOnHandler {
    private final StrawBedSleep sleep;
    public StrawBedBehavior(BlockDefinition block,StrawBedSleep sleep){super(block);this.sleep=sleep;}
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state){
        var pos=context.getClickedPos().relative(context.getHorizontalDirection());var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        if(!StrawBedStructure.known(at)||!at.getWorld().getWorldBorder().isInside(at)||!context.getLevel().getBlock(pos).canBeReplaced(context))return null;
        return state.with(state.<Direction>getProperty("facing"),context.getHorizontalDirection()).with(state.<String>getProperty("part"),"foot").with(state.<Boolean>getProperty("occupied"),false);
    }
    @Override public Object updateShape(Object block,Object[] args){
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);if(!StrawBedStructure.bed(state))return args[0];
        var facing=StrawBedStructure.facing(state);var toward=StrawBedStructure.head(state)?facing.opposite():facing;
        if(DirectionUtils.fromNMSDirection(args[updateShape$direction])!=toward)return args[0];
        var pos=LocationUtils.fromBlockPos(args[updateShape$blockPos]);var at=new Location(LevelProxy.INSTANCE.getWorld(args[updateShape$level]),pos.x(),pos.y(),pos.z());
        if(!StrawBedStructure.known(at)||StrawBedStructure.editing(at))return args[0];
        var other=BlockStateUtils.getNullableCustomBlockState(args[updateShape$neighborState]);if(!StrawBedStructure.pair(state,other))return BlocksProxy.AIR$defaultState;
        return state.with(state.<Boolean>getProperty("occupied"),other.get(other.<Boolean>getProperty("occupied"))).customBlockState().minecraftState();
    }
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){
        if(context.getPlayer()==null)return InteractionResult.PASS;
        var pos=context.getClickedPos();return sleep.use((org.bukkit.entity.Player)context.getPlayer().platformPlayer(),context.getPlayer().minecraftPlayer(),new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z()),state);
    }
    @Override public Object playerWillDestroy(Object block,Object[] args){
        var state=BlockStateUtils.getNullableCustomBlockState(args[2]);var pos=LocationUtils.fromBlockPos(args[1]);
        if(StrawBedStructure.bed(state))sleep.destroyOther(new Location(LevelProxy.INSTANCE.getWorld(args[0]),pos.x(),pos.y(),pos.z()),state,args[3]);
        return args[2];
    }
    @Override
    public void fallOn(Object block, Object[] args) {
        Object[] half = args.clone();
        double distance = ((Number) args[4]).doubleValue() * 0.5d;
        half[4] = VersionHelper.isOrAbove1_21_5 ? Double.valueOf(distance) : Float.valueOf((float) distance);
        super.fallOn(block, half);
    }
}
