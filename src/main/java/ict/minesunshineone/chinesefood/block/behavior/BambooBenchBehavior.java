package ict.minesunshineone.chinesefood.block.behavior;

import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructureBench;
import net.kaleidoscope.lib.block.StructureNeighbors;
import net.kaleidoscope.lib.block.StructurePlacement;
import ict.minesunshineone.chinesefood.block.entity.BambooBenchController;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class BambooBenchBehavior extends BukkitBlockBehavior implements EntityBlock {
    public static final String ID = "kaleidoscope_chinesefood:stripped_bamboo_bench";
    private record PendingLock(int x, int y, int z, boolean locked, long nanos) { }
    private static final ThreadLocal<PendingLock> PENDING_LOCK = new ThreadLocal<>();
    public BambooBenchBehavior(BlockDefinition block) { super(block); }
    @Override public void initControllerId(int id) { }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) {
        PendingLock pending = PENDING_LOCK.get();
        boolean locked = false;
        if (pending != null) {
            long age = System.nanoTime() - pending.nanos();
            if (age < 1_000_000_000L && pending.x() == entity.pos.x() && pending.y() == entity.pos.y() && pending.z() == entity.pos.z()) {
                PENDING_LOCK.remove();
                locked = pending.locked();
            } else if (age >= 1_000_000_000L) {
                PENDING_LOCK.remove();
            }
        }
        return new BambooBenchController(entity, this, locked);
    }

    private boolean isLocked(Location location) {
        var controller = BlockControllers.interactive(location, BambooBenchController.class);
        return controller != null && controller.locked();
    }

    public ImmutableBlockState connected(Location location, ImmutableBlockState state) {
        if (isLocked(location)) return state;
        return connectedUnlocked(location, state);
    }

    private ImmutableBlockState connectedUnlocked(Location location, ImmutableBlockState state) {
        var facing = StructureNeighbors.facing(state).axis();
        return StructureBench.connected(location, state, facing == Direction.Axis.Z,
                (at, other) -> StructureNeighbors.facing(other).axis() == facing && !isLocked(at));
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        boolean locked = context.getPlayer() != null && context.getPlayer().isSecondaryUseActive();
        var pos = context.getClickedPos();
        PENDING_LOCK.set(new PendingLock(pos.x(), pos.y(), pos.z(), locked, System.nanoTime()));
        state = StructureNeighbors.facing(state, context.getHorizontalDirection().opposite())
                .with(state.<Integer>getProperty("position"), 0);
        if (locked) return state;
        var next = connectedUnlocked(StructurePlacement.clicked(context), state);
        return next == null ? state : next;
    }
    @Override public Object updateShape(Object block, Object[] args) {
        var state = BlockStateUtils.getOptionalCustomBlockState(args[0]).orElse(null);
        if (state == null || state.owner().value() != blockDefinition) return args[0];
        var facing = StructureNeighbors.facing(state);
        var changed = DirectionUtils.fromNMSDirection(args[updateShape$direction]).axis();
        if (changed == Direction.Axis.Y || changed == facing.axis()) return args[0];
        var pos = LocationUtils.fromBlockPos(args[updateShape$blockPos]);
        var location = new Location(LevelProxy.INSTANCE.getWorld(args[updateShape$level]), pos.x(), pos.y(), pos.z());
        if (!BlockControllers.owned(location)) return args[0];
        var next = connected(location, state);
        if (next == null) {
            var controller = BlockControllers.existing(location.getWorld(), pos, BambooBenchController.class);
            if (controller != null) controller.retry();
            return args[0];
        }
        return next.customBlockState().minecraftState();
    }
    @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) { return sit(context, false); }
    @Override public InteractionResult useWithoutItem(UseOnContext context, ImmutableBlockState state) { return sit(context, true); }
    private InteractionResult sit(UseOnContext context, boolean emptyHand) {
        var player = context.getPlayer();
        if (player == null || player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.FAIL;
        // Preserve item placement, but never fall through to CE's empty-hand seat_block.
        InteractionResult unavailable = emptyHand ? InteractionResult.FAIL : InteractionResult.PASS;
        var plugin = JavaPlugin.getPlugin(KaleidoscopeChineseFoodPlugin.class);
        if (!plugin.isEnabled() || !plugin.features().enabled("furniture-seating")) return unavailable;
        return StructureBench.sit(context, blockDefinition, unavailable);
    }
}
