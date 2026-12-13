package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.StrawBedStructure;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.kaleidoscope.lib.block.GuardedBlockItemBehavior;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.kaleidoscope.lib.block.StructurePlacement.Cell;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import org.bukkit.Location;
import org.bukkit.block.BlockState;

public final class StrawBedItemBehavior extends GuardedBlockItemBehavior {
    private static final class Placement {
        final BlockPlaceContext context;
        AutoCloseable scope;
        Placement(BlockPlaceContext context) { this.context = context; }
    }

    private final ThreadLocal<Placement> active = new ThreadLocal<>();
    private final BooleanSupplier enabled;

    public StrawBedItemBehavior(BooleanSupplier enabled) {
        super(Key.of(StrawBedStructure.ID), Key.of(StrawBedStructure.ID));
        this.enabled = enabled;
    }

    @Override public InteractionResult place(BlockPlaceContext context) {
        if (!enabled.getAsBoolean() || active.get() != null || !StrawBedStructure.known(StructurePlacement.clicked(context))) {
            return InteractionResult.FAIL;
        }
        Placement placement = new Placement(context);
        active.set(placement);
        try {
            return super.place(context);
        } catch (StructurePlacement.Rejected rejected) {
            return InteractionResult.FAIL;
        } finally {
            active.remove();
            try {
                if (placement.scope != null) placement.scope.close();
            } catch (Exception error) {
                throw new IllegalStateException("Cannot close bed placement", error);
            }
        }
    }

    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        var result = super.updateBlockStateProperties(state, item);
        return result.with(result.<String>getProperty("part"), "foot");
    }

    @Override protected boolean placeBlock(Location at, ImmutableBlockState foot, List<BlockState> revert) {
        Placement placement = active.get();
        if (placement == null) throw new IllegalStateException("Bed placement context missing");
        // The item's state properties can override the preview facing. Guard the actual pair through CE cancellation.
        var other = StrawBedStructure.other(at, foot);
        if (!StructurePlacement.fits(placement.context, List.of(other))) throw new StructurePlacement.Rejected();
        placement.scope = StrawBedStructure.edit(at, other);
        var head = new Cell(other, foot.with(foot.<String>getProperty("part"), "head"));
        return StructurePlacement.pair(new Cell(at, foot), head, revert, () -> super.placeBlock(at, foot, revert));
    }
}
