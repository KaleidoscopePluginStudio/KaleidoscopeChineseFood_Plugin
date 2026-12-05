package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.BambooBenchBehavior;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import org.bukkit.event.*;
import java.util.*;

/** shortcut: the stair carrier approximates client collision; exact source boxes are server-side pending a verified client shape path. */
public final class BambooBenchShape implements BlockShape, Listener, AutoCloseable {
    private record Binding(BlockShape original, List<Object> states) { }
    private final Map<DelegatingBlock, Binding> bindings = new IdentityHashMap<>();
    private volatile Map<Object, Object> shapes = Map.of();
    private final Map<String, Object> sourceShapes = new HashMap<>();
    public BambooBenchShape() {
        try {
            Class<?> voxel = Class.forName("net.minecraft.world.phys.shapes.VoxelShape");
            var union = Class.forName("net.minecraft.world.phys.shapes.Shapes").getMethod("or", voxel, voxel);
            for (String facing : List.of("north", "east", "south", "west")) for (int position = 0; position < 4; position++) {
                double[][] boxes = BambooBenchRules.boxes(facing, position);
                sourceShapes.put(facing + position, union.invoke(null, shape(boxes[0]), shape(boxes[1])));
            }
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot build native bench shapes", error); }
    }
    private static Object shape(double[] b) { return ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(b[0]/16, b[1]/16, b[2]/16, b[3]/16, b[4]/16, b[5]/16)); }
    @EventHandler public void reload(CraftEngineReloadEvent event) { bind(); }
    public void bind() {
        close(); var definition = CraftEngineBlocks.byId(Key.of(BambooBenchBehavior.ID)); if (definition == null) return;
        Map<Object, Object> next = new IdentityHashMap<>();
        for (var state : definition.getPossibleStates(new CompoundTag())) {
            Object raw = state.customBlockState().minecraftState(); Object owner = BlockStateUtils.getBlockOwner(raw);
            if (!(owner instanceof DelegatingBlock block)) throw new IllegalStateException("CE bamboo bench cannot delegate its shape");
            bindings.computeIfAbsent(block, ignored -> new Binding(block.shapeDelegate().value(), new ArrayList<>())).states.add(raw);
            String facing = state.get(state.<Direction>getProperty("facing")).name().toLowerCase(Locale.ROOT);
            next.put(raw, sourceShapes.get(facing + state.get(state.<Integer>getProperty("position"))));
        }
        shapes = Collections.unmodifiableMap(next);
        bindings.forEach((block, binding) -> { block.shapeDelegate().bindValue(this); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state)); });
    }
    @Override public Object getShape(Object block, Object state, Object world, Object pos, Object context) { return shapes.getOrDefault(state, sourceShapes.get("north0")); }
    @Override public Object getCollisionShape(Object block, Object state, Object world, Object pos, Object context) { return getShape(block, state, world, pos, context); }
    @Override public Object getSupportShape(Object block, Object state, Object world, Object pos) { return getShape(block, state, world, pos, null); }
    @Override public void close() {
        bindings.forEach((block, binding) -> {
            if (block.shapeDelegate().value() != this) return;
            block.shapeDelegate().bindValue(binding.original); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state));
        });
        bindings.clear(); shapes = Map.of();
    }
}
