package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.behavior.MooncakeBehavior;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;

public final class MooncakeItemBehavior extends GuardedBlockItemBehavior {
    public MooncakeItemBehavior() {
        super(Key.of(MooncakeBehavior.ITEM), Key.of(MooncakeBehavior.BLOCK));
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        var at = StructurePlacement.clicked(context);
        if (!BlockControllers.owned(at)) return InteractionResult.FAIL;
        var state = CraftEngineBlocks.getCustomBlockState(at.getBlock());
        return MooncakeBehavior.mooncake(state) ? MooncakeBehavior.append(context, state, true) : super.place(context);
    }
}
