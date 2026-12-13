package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.FreezerStructure;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.kaleidoscope.lib.block.StructurePlacement.Cell;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.bukkit.item.behavior.BlockItemBehavior;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import java.util.List;

public final class FreezerItemBehavior extends BlockItemBehavior {
    private static final ThreadLocal<BlockPlaceContext> ACTIVE = new ThreadLocal<>();
    public FreezerItemBehavior(Key id) { super(id); }
    @Override public InteractionResult useOnBlock(UseOnContext context) {
        return StructurePlacement.local(context) ? super.useOnBlock(context) : InteractionResult.FAIL;
    }
    @Override public InteractionResult place(BlockPlaceContext context) {
        Location lower = StructurePlacement.clicked(context);
        if (!BlockControllers.owned(lower) || !BlockControllers.owned(lower.getWorld(), context.getAgainstPos())) {
            return InteractionResult.FAIL;
        }
        var previous = ACTIVE.get(); ACTIVE.set(context);
        try (var scope = FreezerStructure.placement(lower)) { return super.place(context); }
        catch (StructurePlacement.Rejected rejected) { return InteractionResult.FAIL; }
        catch (RuntimeException error) { throw error; }
        catch (Exception error) { throw new IllegalStateException("Could not close freezer placement scope", error); }
        finally { if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous); }
    }
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        var next = super.updateBlockStateProperties(state, item);
        return FreezerStructure.withDoorState(next, false, false, false);
    }
    @Override protected boolean placeBlock(Location location, ImmutableBlockState lower, List<BlockState> revert) {
        var context = ACTIVE.get();
        if (context == null) throw new IllegalStateException("Freezer placement context is missing");
        if (!FreezerStructure.fits(context, location)) throw new StructurePlacement.Rejected();
        var upper = new Cell(FreezerStructure.other(location, lower), FreezerStructure.withDoorState(lower, true, false, false));
        return StructurePlacement.pair(new Cell(location, lower), upper, revert,
                () -> super.placeBlock(location, lower, revert));
    }
}
