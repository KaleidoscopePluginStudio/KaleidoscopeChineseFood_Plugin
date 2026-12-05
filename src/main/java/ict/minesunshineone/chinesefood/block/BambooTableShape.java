package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import org.bukkit.event.*;
import java.util.*;

/** shortcut: the client trapdoor is 3/16 thick; source server collision is 4/16 until a suitable client carrier exists. */
public final class BambooTableShape implements BlockShape, Listener, AutoCloseable {
    private record Binding(BlockShape original, List<Object> states) { }
    private final Map<DelegatingBlock, Binding> bindings = new IdentityHashMap<>();
    private final Object selection = ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(0, 0, 0, 1, 1, 1));
    private final Object collision = ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(0, .75, 0, 1, 1, 1));
    @EventHandler public void reload(CraftEngineReloadEvent event) { bind(); }
    public void bind() {
        close(); var definition = CraftEngineBlocks.byId(Key.of(BambooTableStructure.ID)); if (definition == null) return;
        for (var state : definition.getPossibleStates(new CompoundTag())) {
            Object raw = state.customBlockState().minecraftState(); Object owner = BlockStateUtils.getBlockOwner(raw);
            if (!(owner instanceof DelegatingBlock block)) throw new IllegalStateException("CE table cannot delegate its shape");
            bindings.computeIfAbsent(block, ignored -> new Binding(block.shapeDelegate().value(), new ArrayList<>())).states.add(raw);
        }
        bindings.forEach((block, binding) -> { block.shapeDelegate().bindValue(this); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state)); });
    }
    @Override public Object getShape(Object block, Object state, Object world, Object pos, Object context) { return selection; }
    @Override public Object getCollisionShape(Object block, Object state, Object world, Object pos, Object context) { return collision; }
    @Override public Object getSupportShape(Object block, Object state, Object world, Object pos) { return collision; }
    @Override public void close() {
        bindings.forEach((block, binding) -> {
            if (block.shapeDelegate().value() != this) return;
            block.shapeDelegate().bindValue(binding.original); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state));
        });
        bindings.clear();
    }
}
