package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.world.BlockPos;
import org.bukkit.*;
import java.util.*;

/** The two halves share X/Z and therefore always belong to the same Folia chunk/region. */
public final class FreezerStructure {
    private record Pair(UUID world, int x, int y, int z) { }
    private static final ThreadLocal<Set<Pair>> PLACING = ThreadLocal.withInitial(HashSet::new), REMOVING = ThreadLocal.withInitial(HashSet::new);
    private FreezerStructure() { }
    private static Pair key(Location location, boolean top) { return new Pair(location.getWorld().getUID(), location.getBlockX(), location.getBlockY() - (top ? 1 : 0), location.getBlockZ()); }
    public static boolean top(ImmutableBlockState state) { return state.get(state.<Boolean>getProperty("top"), false); }
    public static boolean freezer(ImmutableBlockState state) { return state != null && state.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.FreezerBehavior.class) != null; }
    public static boolean samePair(ImmutableBlockState first, ImmutableBlockState second) { return freezer(first) && freezer(second) && first.owner() == second.owner() && top(first) != top(second); }
    public static AutoCloseable placement(Location lower) {
        Pair key = key(lower, false); if (!PLACING.get().add(key)) throw new IllegalStateException("Nested freezer placement at the same position");
        return () -> { PLACING.get().remove(key); if (PLACING.get().isEmpty()) PLACING.remove(); };
    }
    public static boolean placing(Location location, ImmutableBlockState state) { return PLACING.get().contains(key(location, top(state))); }
    public static FreezerController controller(Location location) {
        if (!Bukkit.isOwnedByCurrentRegion(location) || !location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return null;
        var entity = BukkitAdaptor.adapt(location.getWorld()).storageWorld().getBlockEntityAtIfLoaded(new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ()));
        return entity == null ? null : entity.controller.get(FreezerController.class, 0);
    }
    public static void removeOther(Location location, ImmutableBlockState state, boolean drops, boolean bodyDrops) {
        Pair key = key(location, top(state)); if (!REMOVING.get().add(key)) return;
        try {
            Location other = location.clone().add(0, top(state) ? -1 : 1, 0);
            if (!Bukkit.isOwnedByCurrentRegion(other) || other.getBlockY() < other.getWorld().getMinHeight() || other.getBlockY() >= other.getWorld().getMaxHeight()) return;
            var block = other.getBlock(); var current = CraftEngineBlocks.getCustomBlockState(block);
            if (!samePair(state, current)) return;
            var controller = controller(other);
            boolean allowed = drops && !placing(location, state);
            if (controller != null && !allowed) controller.suppressDrops(true);
            boolean body = allowed && bodyDrops && !top(current) && Boolean.TRUE.equals(other.getWorld().getGameRuleValue(GameRules.BLOCK_DROPS));
            CraftEngineBlocks.remove(block, null, false, body, false);
        } finally { REMOVING.get().remove(key); if (REMOVING.get().isEmpty()) REMOVING.remove(); }
    }
}
