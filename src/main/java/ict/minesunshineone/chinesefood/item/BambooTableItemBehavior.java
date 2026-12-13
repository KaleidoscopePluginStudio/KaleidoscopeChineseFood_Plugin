package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import net.kaleidoscope.lib.block.GridBlockItemBehavior;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;

public final class BambooTableItemBehavior extends GridBlockItemBehavior {
    public BambooTableItemBehavior() {
        super(Key.of(BambooTableStructure.ID), BambooTableStructure.STRUCTURE);
    }

    @Override protected boolean nativeCheck(BlockPlaceContext context, Object rawPos) {
        var player = context.getPlayer();
        return player == null || CompatBridge.get().blocks().mayUseItemAtUp(
                player.minecraftPlayer(), rawPos, context.getItem().minecraftItem());
    }
}
