package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.BambooTableBehavior;
import ict.minesunshineone.chinesefood.block.entity.BambooTableController;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.kaleidoscope.lib.block.GridMultiBlockStructure;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import org.bukkit.Location;
import org.bukkit.event.Listener;

/** Delegates 2x2 bamboo table geometry, atomic break protection, and removal to {@link GridMultiBlockStructure}. */
public final class BambooTableStructure {
    public static final String ID = "kaleidoscope_chinesefood:stripped_bamboo_eight_immortals_table";
    public static final GridMultiBlockStructure STRUCTURE = GridMultiBlockStructure.table2x2(
            BambooTableBehavior.class,
            BambooTableController.class,
            BambooTableController::validate);

    private BambooTableStructure() { }

    public static boolean table(ImmutableBlockState state) {
        return STRUCTURE.isMember(state);
    }

    public static String facing(ImmutableBlockState state) {
        return GridMultiBlockStructure.facing(state);
    }

    public static Location part(Location anchor, ImmutableBlockState state, String part) {
        return STRUCTURE.part(anchor, state, part);
    }

    public static Location anchor(Location location, ImmutableBlockState state) {
        return STRUCTURE.anchor(location, state);
    }

    public static AutoCloseable placement(Location anchor) {
        return STRUCTURE.placement(anchor);
    }

    public static boolean placing(Location location, ImmutableBlockState state) {
        return STRUCTURE.placing(location, state);
    }

    public static boolean known(Location location) {
        return GridMultiBlockStructure.known(location);
    }

    public static boolean matches(ImmutableBlockState base, ImmutableBlockState candidate, String part) {
        return STRUCTURE.matches(base, candidate, part);
    }

    public static void removeOthers(Location removed, ImmutableBlockState state, KaleidoscopeChineseFoodPlugin plugin) {
        STRUCTURE.removeOthers(removed, state, plugin);
    }

    public static Listener createBreakListener() {
        return STRUCTURE.createBreakListener();
    }
}
