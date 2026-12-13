package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import net.kaleidoscope.lib.block.FixedBlockShape;

/** shortcut: the client carrier box differs from the source; complete client collision work before release. */
public final class PickleJarShape extends FixedBlockShape {
    private static final double[][] BOXES = {{3, 0, 3, 13, 10, 13}, {5, 10, 5, 11, 13, 11}};
    public PickleJarShape() { super(ChineseFoodIds.PICKLE_JAR, BOXES); }
}
