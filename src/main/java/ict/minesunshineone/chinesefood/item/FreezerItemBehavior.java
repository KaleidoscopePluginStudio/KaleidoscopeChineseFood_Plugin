package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.FreezerStructure;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.item.behavior.BlockItemBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import java.util.List;

public final class FreezerItemBehavior extends BlockItemBehavior {
    private static final ThreadLocal<BlockPlaceContext> ACTIVE = new ThreadLocal<>();
    private static final class PlacementRejected extends RuntimeException { }
    public FreezerItemBehavior(Key id) { super(id); }
    @Override public InteractionResult place(BlockPlaceContext context) {
        var pos = context.getClickedPos(); var world = (World) context.getLevel().platformWorld();
        if (!Bukkit.isOwnedByCurrentRegion(new Location(world, pos.x(), pos.y(), pos.z()))) return InteractionResult.FAIL;
        var previous = ACTIVE.get(); ACTIVE.set(context);
        try (var scope = FreezerStructure.placement(new Location(world, pos.x(), pos.y(), pos.z()))) { return super.place(context); }
        catch (PlacementRejected rejected) { return InteractionResult.FAIL; }
        catch (RuntimeException error) { throw error; }
        catch (Exception error) { throw new IllegalStateException("Could not close freezer placement scope", error); }
        finally { if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous); }
    }
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        var next = super.updateBlockStateProperties(state, item);
        return next.with(next.<Boolean>getProperty("top"), false).with(next.<Boolean>getProperty("upper_open"), false).with(next.<Boolean>getProperty("lower_open"), false);
    }
    @Override protected boolean placeBlock(Location location, ImmutableBlockState lower, List<BlockState> revert) {
        Location upper = location.clone().add(0, 1, 0);
        if (!Bukkit.isOwnedByCurrentRegion(upper) || upper.getBlockY() >= upper.getWorld().getMaxHeight()) throw new PlacementRejected();
        var context = ACTIVE.get();
        if (context == null) throw new IllegalStateException("Freezer placement context is missing");
        for (int y = 0; y <= 1; y++) {
            var pos = context.getClickedPos().offset(0, y, 0); var target = location.clone().add(0, y, 0);
            if (!context.getLevel().getBlock(pos).canBeReplaced(context)
                    || context.getPlayer() != null && !BukkitCraftEngine.instance().antiGriefProvider().test((org.bukkit.entity.Player) context.getPlayer().platformPlayer(), Flag.PLACE, target)) throw new PlacementRejected();
        }
        revert.add(upper.getBlock().getState());
        try {
            if (!super.placeBlock(location, lower, revert) || !CraftEngineBlocks.place(upper, lower.with(lower.<Boolean>getProperty("top"), true), false))
                throw new IllegalStateException("Freezer placement did not commit both halves");
            return true;
        } catch (RuntimeException failure) {
            for (BlockState previous : revert) previous.update(true, false);
            throw failure;
        }
    }
}
