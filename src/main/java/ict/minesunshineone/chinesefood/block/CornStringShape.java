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

/** shortcut: vanilla tripwire selection differs from the source outline; revisit when client block shapes can be supplied. */
public final class CornStringShape implements BlockShape, Listener, AutoCloseable {
    private record Binding(BlockShape original, List<Object> states) { }
    private final Map<DelegatingBlock, Binding> bindings = new IdentityHashMap<>();
    private volatile Map<Object,Object> shapes = Map.of();
    private final Object head = box(4,2,4,12,16,12), body = box(3.5,0,3.5,12.5,16,12.5), empty = box(0,0,0,0,0,0);
    private static Object box(double x1,double y1,double z1,double x2,double y2,double z2) {
        return ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(x1/16,y1/16,z1/16,x2/16,y2/16,z2/16));
    }
    @EventHandler public void reload(CraftEngineReloadEvent event) { bind(); }
    public void bind() {
        close(); var definition = CraftEngineBlocks.byId(Key.of("kaleidoscope_chinesefood:corn_ristra")); if (definition == null) return;
        Map<Object,Object> next = new IdentityHashMap<>();
        for (var state : definition.getPossibleStates(new CompoundTag())) {
            Object raw = state.customBlockState().minecraftState(); Object owner = BlockStateUtils.getBlockOwner(raw);
            if (!(owner instanceof DelegatingBlock block)) throw new IllegalStateException("CE corn string cannot delegate its shape");
            bindings.computeIfAbsent(block, ignored -> new Binding(block.shapeDelegate().value(),new ArrayList<>())).states.add(raw);
            next.put(raw,state.get(state.<Boolean>getProperty("is_head")) ? head : body);
        }
        shapes = Collections.unmodifiableMap(next);
        bindings.forEach((block,binding) -> { block.shapeDelegate().bindValue(this); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state)); });
    }
    @Override public Object getShape(Object block,Object state,Object world,Object pos,Object context) { return shapes.getOrDefault(state,head); }
    @Override public Object getCollisionShape(Object block,Object state,Object world,Object pos,Object context) { return empty; }
    @Override public Object getSupportShape(Object block,Object state,Object world,Object pos) { return empty; }
    @Override public void close() {
        bindings.forEach((block,binding) -> { if (block.shapeDelegate().value() == this) { block.shapeDelegate().bindValue(binding.original); binding.states.forEach(state -> BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.initCache(state)); } });
        bindings.clear(); shapes = Map.of();
    }
}
