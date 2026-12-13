package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.BambooBenchRules;
import ict.minesunshineone.chinesefood.block.entity.BambooBenchController;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.block.entity.SeatBlockEntityController;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;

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
        var entity = BukkitAdaptor.adapt(location.getWorld()).storageWorld()
                .getBlockEntityAtIfLoaded(new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ()));
        var controller = entity == null ? null : entity.controller.get(BambooBenchController.class, 0);
        return controller != null && controller.locked();
    }

    private int neighbor(Location location, Direction.Axis facingAxis) {
        if (!location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return 0;
        if (!Bukkit.isOwnedByCurrentRegion(location)) return -1;
        var state = CraftEngineBlocks.getCustomBlockState(location.getBlock());
        return state != null && state.owner().value() == blockDefinition && !isLocked(location)
                && state.get(state.<Direction>getProperty("facing")).axis() == facingAxis ? 1 : 0;
    }
    public ImmutableBlockState connected(Location location, ImmutableBlockState state) {
        if (isLocked(location)) return state;
        return connectedUnlocked(location, state);
    }
    private ImmutableBlockState connectedUnlocked(Location location, ImmutableBlockState state) {
        Direction.Axis facing = state.get(state.<Direction>getProperty("facing")).axis();
        int dx = facing == Direction.Axis.Z ? 1 : 0, dz = facing == Direction.Axis.X ? 1 : 0;
        int negative = neighbor(location.clone().add(-dx, 0, -dz), facing), positive = neighbor(location.clone().add(dx, 0, dz), facing);
        if (negative < 0 || positive < 0) return null;
        return state.with(state.<Integer>getProperty("position"), BambooBenchRules.position(negative == 1, positive == 1));
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        boolean locked = context.getPlayer() != null && context.getPlayer().isSecondaryUseActive();
        var pos = context.getClickedPos();
        PENDING_LOCK.set(new PendingLock(pos.x(), pos.y(), pos.z(), locked, System.nanoTime()));
        state = state.with(state.<Direction>getProperty("facing"), context.getHorizontalDirection().opposite())
                .with(state.<Integer>getProperty("position"), 0);
        if (locked) return state;
        var next = connectedUnlocked(new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z()), state);
        return next == null ? state : next;
    }
    @Override public Object updateShape(Object block, Object[] args) {
        var state = BlockStateUtils.getOptionalCustomBlockState(args[0]).orElse(null);
        if (state == null || state.owner().value() != blockDefinition) return args[0];
        var facing = state.get(state.<Direction>getProperty("facing"));
        var changed = DirectionUtils.fromNMSDirection(args[updateShape$direction]).axis();
        if (changed == Direction.Axis.Y || changed == facing.axis()) return args[0];
        var pos = LocationUtils.fromBlockPos(args[updateShape$blockPos]);
        var location = new Location(LevelProxy.INSTANCE.getWorld(args[updateShape$level]), pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(location)) return args[0];
        var next = connected(location, state);
        if (next == null) {
            var entity = BukkitAdaptor.adapt(location.getWorld()).storageWorld().getBlockEntityAtIfLoaded(pos);
            if (entity != null) { var controller = entity.controller.get(BambooBenchController.class, 0); if (controller != null) controller.retry(); }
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
        var actor = (org.bukkit.entity.Player) player.platformPlayer(); var pos = context.getClickedPos();
        var location = new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(actor) || !Bukkit.isOwnedByCurrentRegion(location) || actor.getGameMode() == GameMode.SPECTATOR) return InteractionResult.FAIL;
        var before = actor.getLocation();
        if (!BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, location)) return InteractionResult.FAIL;
        if (!Bukkit.isOwnedByCurrentRegion(actor) || actor.getWorld() != location.getWorld()
                || actor.getLocation().distanceSquared(before) != 0 || actor.getGameMode() == GameMode.SPECTATOR) return InteractionResult.FAIL;
        var current = CraftEngineBlocks.getCustomBlockState(location.getBlock());
        if (current == null || current.owner().value() != blockDefinition) return InteractionResult.FAIL;
        var entity = context.getLevel().storageWorld().getBlockEntityAtIfLoaded(pos);
        var seat = entity == null ? null : entity.controller.get(SeatBlockEntityController.class, 0);
        // Use CE's seat synchronously after ownership/protection checks; a player-region delayed task could outlive a teleport.
        if (seat != null && seat.spawnSeat(player)) { player.swingHand(context.getHand()); return InteractionResult.SUCCESS_AND_CANCEL; }
        return emptyHand ? InteractionResult.FAIL : InteractionResult.PASS;
    }
}
