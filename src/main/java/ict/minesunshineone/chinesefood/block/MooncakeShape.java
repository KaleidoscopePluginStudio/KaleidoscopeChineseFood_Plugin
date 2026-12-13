package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import net.kaleidoscope.lib.block.FixedBlockShape;

/** shortcut: the client carrier box differs from the source; complete client collision work before release. */
public final class MooncakeShape extends FixedBlockShape {
    private static final double[][] BOXES = {{2, 0, 2, 14, 1, 14}};
    public MooncakeShape() { super(ChineseFoodIds.MOONCAKE_BLOCK, BOXES); }
}
