package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.entity.BambooTableController;
import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.Location;

public final class BambooTableBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final KaleidoscopeChineseFoodPlugin plugin;
    public BambooTableBehavior(BlockDefinition block, KaleidoscopeChineseFoodPlugin plugin) { super(block); this.plugin = plugin; }
    @Override public void initControllerId(int id) { }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) { return new BambooTableController(entity, plugin); }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        return state.with(state.<Direction>getProperty("facing"), context.getHorizontalDirection()).with(state.<String>getProperty("part"), "right_bottom");
    }
    @Override public Object updateShape(Object block, Object[] args) {
        if (DirectionUtils.fromNMSDirection(args[updateShape$direction]).axis() == Direction.Axis.Y) return args[0];
        var pos = LocationUtils.fromBlockPos(args[updateShape$blockPos]);
        var world = LevelProxy.INSTANCE.getWorld(args[updateShape$level]);
        if (!BambooTableStructure.known(new Location(world, pos.x(), pos.y(), pos.z()))) return args[0];
        var entity = BukkitAdaptor.adapt(world).storageWorld().getBlockEntityAtIfLoaded(pos);
        if (entity != null) { var controller = entity.controller.get(BambooTableController.class, 0); if (controller != null) controller.requestValidation(); }
        return args[0];
    }
}
