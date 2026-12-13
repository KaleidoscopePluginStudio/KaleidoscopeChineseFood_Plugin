package ict.minesunshineone.chinesefood.block;

import java.util.Arrays;
import java.util.List;

/** Storage compatibility checks; runs without initializing a plugin or a world. */
public final class StructureStateContracts {
    private StructureStateContracts() { }

    public static void main(String[] args) {
        check(BambooTableRules.PARTS.equals(List.of("right_bottom", "left_bottom", "right_top", "left_top")), "table parts");
        check(Arrays.equals(BambooTableRules.offset("east", "left_top"), new int[] {1, -1}), "table rotation");
        check(BambooBenchRules.position(false, false) == 0 && BambooBenchRules.position(true, false) == 1
                && BambooBenchRules.position(true, true) == 2 && BambooBenchRules.position(false, true) == 3, "bench positions");
        String[] names = {"down", "down_open", "down", "down_open", "up", "up_down_open", "up_open", "up_both_open"};
        for (int bits = 0; bits < names.length; bits++) {
            boolean top = (bits & 4) != 0, upperOpen = (bits & 2) != 0, lowerOpen = (bits & 1) != 0;
            String state = FreezerStructure.doorState(top, upperOpen, lowerOpen);
            check(state.equals(names[bits]), "door_state " + bits);
            check(FreezerStructure.isTop(state) == top, "half " + bits);
            check(FreezerStructure.isUpperOpen(state) == (top && upperOpen), "upper door " + bits);
            check(FreezerStructure.isLowerOpen(state) == lowerOpen, "lower door " + bits);
        }
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }
}
