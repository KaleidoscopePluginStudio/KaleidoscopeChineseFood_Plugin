package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.addons.block.FixedBlockShape;

/** shortcut: the client carrier box differs from the source; complete client collision work before release. */
public final class MooncakeShape extends FixedBlockShape {
    private static final double[][] BOXES = {{2, 0, 2, 14, 1, 14}};
    public MooncakeShape() { super("kaleidoscope_chinesefood:mooncake_block", BOXES); }
}
