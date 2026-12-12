package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.BambooBenchBehavior;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kaleidoscope.lib.block.ShapeStateCache;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.BlockShape;
import net.momirealms.craftengine.core.block.DelegatingBlock;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Registers exact bench stair collision boxes on the barrier carrier across CraftEngine reloads. */
public final class BambooBenchShape implements BlockShape, Listener, AutoCloseable {
    private record Binding(BlockShape original, List<Object> states) { }
    private final Map<DelegatingBlock, Binding> bindings = new IdentityHashMap<>();
    private volatile Map<Object, Object> shapes = Map.of();
    private final Map<String, Object> sourceShapes = new HashMap<>();

    public BambooBenchShape() {
        for (String facing : List.of("north", "east", "south", "west")) {
            for (int position = 0; position < 4; position++) {
                double[][] boxes = BambooBenchRules.boxes(facing, position);
                this.sourceShapes.put(facing + position, ShapesProxy.INSTANCE.or(shape(boxes[0]), shape(boxes[1])));
            }
        }
    }

    private static Object shape(double[] b) {
        return ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(
                b[0] / 16.0, b[1] / 16.0, b[2] / 16.0,
                b[3] / 16.0, b[4] / 16.0, b[5] / 16.0));
    }

    @EventHandler
    public void reload(CraftEngineReloadEvent event) {
        bind();
    }

    public synchronized void bind() {
        close();
        BlockDefinition definition = CraftEngineBlocks.byId(Key.of(BambooBenchBehavior.ID));
        if (definition == null) {
            return;
        }
        Map<Object, Object> next = new IdentityHashMap<>();
        for (ImmutableBlockState state : definition.getPossibleStates(new CompoundTag())) {
            Object raw = state.customBlockState().minecraftState();
            Object owner = BlockStateUtils.getBlockOwner(raw);
            if (!(owner instanceof DelegatingBlock block)) {
                throw new IllegalStateException("CE bamboo bench cannot delegate its shape");
            }
            this.bindings.computeIfAbsent(block, ignored -> new Binding(block.shapeDelegate().value(), new ArrayList<>()))
                    .states().add(raw);
            String facing = state.get(state.<Direction>getProperty("facing")).name().toLowerCase(Locale.ROOT);
            next.put(raw, this.sourceShapes.get(facing + state.get(state.<Integer>getProperty("position"))));
        }
        this.shapes = Collections.unmodifiableMap(next);
        this.bindings.forEach((block, binding) -> {
            block.shapeDelegate().bindValue(this);
            binding.states().forEach(ShapeStateCache::rebuildGeometry);
        });
    }

    @Override
    public Object getShape(Object block, Object state, Object world, Object pos, Object context) {
        return this.shapes.getOrDefault(state, this.sourceShapes.get("north0"));
    }

    @Override
    public Object getCollisionShape(Object block, Object state, Object world, Object pos, Object context) {
        return getShape(block, state, world, pos, context);
    }

    @Override
    public Object getSupportShape(Object block, Object state, Object world, Object pos) {
        return getShape(block, state, world, pos, null);
    }

    @Override
    public synchronized void close() {
        this.bindings.forEach((block, binding) -> {
            if (block.shapeDelegate().value() != this) {
                return;
            }
            block.shapeDelegate().bindValue(binding.original());
            binding.states().forEach(ShapeStateCache::rebuildGeometry);
        });
        this.bindings.clear();
        this.shapes = Map.of();
    }
}
