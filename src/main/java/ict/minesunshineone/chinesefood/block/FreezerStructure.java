package ict.minesunshineone.chinesefood.block;

import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructureEdits;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import org.bukkit.*;
import java.util.*;

/** The two halves share X/Z and therefore always belong to the same Folia chunk/region. */
public final class FreezerStructure {
    public static final String DOOR_STATE = "door_state";
    public static final String DOWN = "down";
    public static final String DOWN_OPEN = "down_open";
    public static final String UP = "up";
    public static final String UP_OPEN = "up_open";
    public static final String UP_DOWN_OPEN = "up_down_open";
    public static final String UP_BOTH_OPEN = "up_both_open";
    private static final StructureEdits PLACING = new StructureEdits();
    private static final StructureEdits REMOVING = new StructureEdits();
    private FreezerStructure() { }

    private static Location lower(Location at, ImmutableBlockState state) {
        return top(state) ? at.clone().subtract(0, 1, 0) : at;
    }

    public static Location other(Location at, ImmutableBlockState state) {
        return at.clone().add(0, top(state) ? -1 : 1, 0);
    }

    public static boolean fits(BlockPlaceContext context, Location lower) {
        return StructurePlacement.fits(context, List.of(lower, lower.clone().add(0, 1, 0)));
    }

    public static String doorState(ImmutableBlockState state) { return state.get(state.<String>getProperty(DOOR_STATE), DOWN); }
    public static boolean isTop(String doorState) { return !DOWN.equals(doorState) && !DOWN_OPEN.equals(doorState); }
    public static boolean isUpperOpen(String doorState) { return UP_OPEN.equals(doorState) || UP_BOTH_OPEN.equals(doorState); }
    public static boolean isLowerOpen(String doorState) { return DOWN_OPEN.equals(doorState) || UP_DOWN_OPEN.equals(doorState) || UP_BOTH_OPEN.equals(doorState); }
    public static String doorState(boolean top, boolean upperOpen, boolean lowerOpen) {
        if (!top) return lowerOpen ? DOWN_OPEN : DOWN;
        return upperOpen ? (lowerOpen ? UP_BOTH_OPEN : UP_OPEN) : (lowerOpen ? UP_DOWN_OPEN : UP);
    }
    public static ImmutableBlockState withDoorState(ImmutableBlockState state, boolean top, boolean upperOpen, boolean lowerOpen) {
        return state.with(state.<String>getProperty(DOOR_STATE), doorState(top, upperOpen, lowerOpen));
    }
    public static boolean top(ImmutableBlockState state) { return isTop(doorState(state)); }
    public static boolean upperOpen(ImmutableBlockState state) { return isUpperOpen(doorState(state)); }
    public static boolean lowerOpen(ImmutableBlockState state) { return isLowerOpen(doorState(state)); }
    public static boolean freezer(ImmutableBlockState state) { return state != null && state.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.FreezerBehavior.class) != null; }
    public static boolean samePair(ImmutableBlockState first, ImmutableBlockState second) { return freezer(first) && freezer(second) && first.owner() == second.owner() && top(first) != top(second); }
    public static AutoCloseable placement(Location lower) {
        return PLACING.enter(lower);
    }
    public static boolean placing(Location location, ImmutableBlockState state) {
        return PLACING.contains(lower(location, state));
    }
    public static FreezerController controller(Location location) {
        return BlockControllers.interactive(location, FreezerController.class);
    }
    public static void removeOther(Location location, ImmutableBlockState state, boolean drops, boolean bodyDrops) {
        Location lower = lower(location, state);
        if (REMOVING.contains(lower) || PLACING.contains(lower)) return;
        try (var ignored = REMOVING.enter(lower)) {
            Location other = other(location, state);
            if (!BlockControllers.owned(other)) return;
            var block = other.getBlock(); var current = CraftEngineBlocks.getCustomBlockState(block);
            if (!samePair(state, current)) return;
            var controller = controller(other);
            if (controller != null && !drops) controller.suppressDrops(true);
            boolean body = drops && bodyDrops && !top(current) && net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(other.getWorld());
            CraftEngineBlocks.remove(block, null, false, body, false);
        }
    }
}
