package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.BannerGroups;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class BannerItemBehavior extends net.kaleidoscope.lib.block.GuardedBlockItemBehavior {
    private static final class Placement {
        final BlockPlaceContext context;
        BlockState previous;
        ImmutableBlockState placed;
        Placement(BlockPlaceContext context) { this.context = context; }
    }

    private static final ThreadLocal<Placement> ACTIVE = new ThreadLocal<>();
    private final BooleanSupplier enabled;

    public BannerItemBehavior(BooleanSupplier enabled) {
        super(Key.of(BannerGroups.ID), Key.of(BannerGroups.ID));
        this.enabled = enabled;
    }

    @Override public InteractionResult place(BlockPlaceContext context) {
        if (!enabled.getAsBoolean() || ACTIVE.get() != null) return InteractionResult.FAIL;
        var at = StructurePlacement.clicked(context);
        if (!BannerGroups.known(at)) return InteractionResult.FAIL;
        var placement = new Placement(context);
        ACTIVE.set(placement);
        try {
            return super.place(context);
        } catch (RuntimeException failure) {
            if (placement.placed != null && BannerGroups.known(at)
                    && CraftEngineBlocks.getCustomBlockState(at.getBlock()) == placement.placed) {
                if (!placement.previous.update(true, false)) throw new IllegalStateException("Banner rollback failed", failure);
            }
            if (failure instanceof StructurePlacement.Rejected) return InteractionResult.FAIL;
            throw failure;
        } finally {
            ACTIVE.remove();
        }
    }

    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        var result = super.updateBlockStateProperties(state, item);
        return result.with(result.<String>getProperty("part"), "single");
    }

    @Override protected boolean placeBlock(Location at, ImmutableBlockState state, List<BlockState> revert) {
        if (!super.placeBlock(at, state, revert)) throw new StructurePlacement.Rejected();
        ACTIVE.get().previous = revert.getFirst();
        ACTIVE.get().placed = state;
        return true;
    }

    public static void finish(Location at) {
        var placement = ACTIVE.get();
        if (placement == null) throw new IllegalStateException("Banner placement scope missing");
        var actor = (org.bukkit.entity.Player) placement.context.getPlayer().platformPlayer();
        var controller = BannerGroups.controller(at);
        if (controller == null || !BannerGroups.join(controller, actor)) throw new StructurePlacement.Rejected();
    }
}
