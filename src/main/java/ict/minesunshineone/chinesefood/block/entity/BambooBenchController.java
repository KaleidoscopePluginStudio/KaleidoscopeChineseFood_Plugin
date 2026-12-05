package ict.minesunshineone.chinesefood.block.entity;

import ict.minesunshineone.chinesefood.block.behavior.BambooBenchBehavior;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.world.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;

public final class BambooBenchController extends BlockEntityController {
    private final BambooBenchBehavior behavior;
    private boolean retry;
    private int ticks;
    public BambooBenchController(BlockEntity entity, BambooBenchBehavior behavior) { super(entity); this.behavior = behavior; }
    public void retry() { retry = true; }
    @Override public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper((w, pos, s, controller) -> { if (retry && ++ticks % 20 == 0) refresh(); });
    }
    @Override public void onLoad() {
        refresh();
        var chunks = new java.util.HashSet<Long>();
        for (int[] delta : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
            var target = new BlockPos(blockEntity.pos.x() + delta[0], blockEntity.pos.y(), blockEntity.pos.z() + delta[1]);
            if (target.x() >> 4 == blockEntity.pos.x() >> 4 && target.z() >> 4 == blockEntity.pos.z() >> 4) continue;
            if (chunks.add(ChunkPos.asLong(target.x() >> 4, target.z() >> 4))) subscribeChunkLoad(target, this::refresh);
        }
    }
    private void refresh() {
        if (!blockEntity.isValid()) return;
        var location = new Location((org.bukkit.World) blockEntity.world.world().platformWorld(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(location)) { retry = true; return; }
        var next = behavior.connected(location, blockEntity.blockState);
        retry = next == null;
        if (next != null && next != blockEntity.blockState && CraftEngineBlocks.place(location, next, false)) {
            blockEntity.setBlockState(next); blockEntity.world.blockEntityChanged(blockEntity.pos);
        }
    }
}
