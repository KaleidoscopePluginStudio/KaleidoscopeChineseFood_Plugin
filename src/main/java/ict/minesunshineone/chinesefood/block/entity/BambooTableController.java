package ict.minesunshineone.chinesefood.block.entity;

import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.kaleidoscope.lib.block.GridBlockController;
import net.momirealms.craftengine.core.block.entity.BlockEntity;

public final class BambooTableController extends GridBlockController {
    public BambooTableController(BlockEntity entity, KaleidoscopeChineseFoodPlugin plugin) {
        super(entity, plugin, BambooTableStructure.STRUCTURE);
    }
}
