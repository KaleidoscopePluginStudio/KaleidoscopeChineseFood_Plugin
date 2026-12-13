package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import net.kaleidoscope.lib.block.ShapeStateCache;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;
import org.bukkit.event.*;
import java.util.*;

/** shortcut: the vanilla carrier keeps a different client box; complete carrier/client collision work before release. */
public final class BowlStackShape implements BlockShape, Listener, AutoCloseable {
    private static final double[][] BOXES = {{2, 0, 1, 14, 5, 15}, {1, 0, 2, 15, 5, 14}};
    private record Binding(BlockShape original, List<Object> states) { }
    private final Map<DelegatingBlock, Binding> bindings = new IdentityHashMap<>();
    private volatile Map<Object, Object> shapes = Map.of();
    private final Object northSouth = shape(BOXES[0]), eastWest = shape(BOXES[1]);
    private static Object shape(double[] box) { return ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(box[0] / 16, box[1] / 16, box[2] / 16, box[3] / 16, box[4] / 16, box[5] / 16)); }
    @EventHandler public void reload(CraftEngineReloadEvent event) { bind(); }
    public void bind() {
        close(); var definition = CraftEngineBlocks.byId(Key.of(ChineseFoodIds.BOWL_STACK)); if (definition == null) return;
        Map<Object, Object> next = new IdentityHashMap<>();
        for (var state : definition.getPossibleStates(new CompoundTag())) {
            Object raw = state.customBlockState().minecraftState(); Object owner = BlockStateUtils.getBlockOwner(raw);
            if (!(owner instanceof DelegatingBlock block)) throw new IllegalStateException("CE bowl rack cannot delegate its shape");
            bindings.computeIfAbsent(block, ignored -> new Binding(block.shapeDelegate().value(), new ArrayList<>())).states.add(raw);
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            next.put(raw, facing == Direction.EAST || facing == Direction.WEST ? eastWest : northSouth);
        }
        shapes = Collections.unmodifiableMap(next);
        bindings.forEach((block, binding) -> { block.shapeDelegate().bindValue(this); binding.states.forEach(state -> ShapeStateCache.rebuildGeometry(state)); });
    }
    @Override public Object getShape(Object block, Object state, Object world, Object pos, Object context) { return shapes.getOrDefault(state, northSouth); }
    @Override public Object getCollisionShape(Object block, Object state, Object world, Object pos, Object context) { return getShape(block, state, world, pos, context); }
    @Override public Object getSupportShape(Object block, Object state, Object world, Object pos) { return shapes.getOrDefault(state, northSouth); }
    @Override public void close() {
        bindings.forEach((block, binding) -> {
            if (block.shapeDelegate().value() != this) return;
            block.shapeDelegate().bindValue(binding.original); binding.states.forEach(state -> ShapeStateCache.rebuildGeometry(state));
        });
        bindings.clear(); shapes = Map.of();
    }
}
