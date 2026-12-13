package ict.minesunshineone.chinesefood.block;

import java.util.List;
import net.kaleidoscope.lib.block.GridMultiBlockStructure;

public final class BambooTableRules {
    public static final List<String> PARTS = GridMultiBlockStructure.TABLE_2X2_PARTS;

    private BambooTableRules() { }

    public static int[] offset(String facing, String part) {
        return GridMultiBlockStructure.offset2x2(facing, part);
    }
}
