package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.FreezerStructure;
import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.*;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.BlocksProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;

public final class FreezerBehavior extends BukkitBlockBehavior implements EntityBlock, WorldlyContainerHolder {
    private final KaleidoscopeChineseFoodPlugin plugin;
    public FreezerBehavior(BlockDefinition definition, KaleidoscopeChineseFoodPlugin plugin) { super(definition); this.plugin = plugin; }
    @Override public void initControllerId(int id) { }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) { return new FreezerController(entity, plugin); }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        var pos = context.getClickedPos(); var world = (World) context.getLevel().platformWorld();
        if (pos.y() + 1 >= world.getMaxHeight()) return null;
        for (int y = 0; y <= 1; y++) {
            var target = pos.offset(0, y, 0); var location = new Location(world, target.x(), target.y(), target.z());
            if (!Bukkit.isOwnedByCurrentRegion(location) || !context.getLevel().getBlock(target).canBeReplaced(context)) return null;
            if (context.getPlayer() != null && !BukkitCraftEngine.instance().antiGriefProvider().test((Player) context.getPlayer().platformPlayer(), Flag.PLACE, location)) return null;
        }
        return FreezerStructure.withDoorState(
                state.with(state.<Direction>getProperty("facing"), context.getHorizontalDirection().opposite()),
                false, false, false);
    }
    @Override public Object updateShape(Object block, Object[] args) {
        var state = BlockStateUtils.getNullableCustomBlockState(args[0]); if (state == null) return args[0];
        Direction direction = DirectionUtils.fromNMSDirection(args[updateShape$direction]);
        boolean top = FreezerStructure.top(state);
        if (direction != (top ? Direction.DOWN : Direction.UP)) return args[0];
        var pos = LocationUtils.fromBlockPos(args[updateShape$blockPos]); var world = LevelProxy.INSTANCE.getWorld(args[updateShape$level]);
        if (FreezerStructure.placing(new Location(world, pos.x(), pos.y(), pos.z()), state)) return args[0];
        var neighbor = BlockStateUtils.getNullableCustomBlockState(args[updateShape$neighborState]);
        if (!FreezerStructure.samePair(state, neighbor)) return BlocksProxy.AIR$defaultState;
        var next = state.with(state.<Direction>getProperty("facing"), neighbor.get(neighbor.<Direction>getProperty("facing")));
        if (top) {
            next = FreezerStructure.withDoorState(next, true, FreezerStructure.upperOpen(state), FreezerStructure.lowerOpen(neighbor));
        } else {
            next = FreezerStructure.withDoorState(next, false, false, FreezerStructure.lowerOpen(state));
        }
        return next.customBlockState().minecraftState();
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context, ImmutableBlockState state) { return true; }
    @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!plugin.isEnabled() || context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        Player player = (Player) context.getPlayer().platformPlayer(); var pos = context.getClickedPos();
        Location location = new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(location)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.OPEN_CONTAINER, location)) return InteractionResult.FAIL;
        var controller = FreezerStructure.controller(location);
        return controller != null && controller.open(player) ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.FAIL;
    }
    @Override public Object getContainer(Object block, Object[] args) {
        var pos = LocationUtils.fromBlockPos(args[2]); var controller = FreezerStructure.controller(new Location(LevelProxy.INSTANCE.getWorld(args[1]), pos.x(), pos.y(), pos.z()));
        return controller == null ? null : controller.container();
    }
}
