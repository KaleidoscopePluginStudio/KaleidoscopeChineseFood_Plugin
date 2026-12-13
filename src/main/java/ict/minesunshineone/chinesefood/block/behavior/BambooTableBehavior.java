package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.entity.BambooTableController;
import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.kaleidoscope.lib.block.GridBlockBehavior;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.entity.*;

public final class BambooTableBehavior extends GridBlockBehavior {
    private final KaleidoscopeChineseFoodPlugin plugin;
    public BambooTableBehavior(BlockDefinition block, KaleidoscopeChineseFoodPlugin plugin) { super(block, BambooTableStructure.STRUCTURE, BambooTableController.class); this.plugin = plugin; }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) { return new BambooTableController(entity, plugin); }
}
