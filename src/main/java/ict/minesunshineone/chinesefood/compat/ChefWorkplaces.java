package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.bootstrap.ChefRegistry;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.event.*;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import java.util.function.*;

/** Native POI lookups use an immutable CE-state snapshot; no villager or world polling. */
public final class ChefWorkplaces implements Listener,AutoCloseable {
    private final JavaPlugin plugin;private final Object stove;
    private volatile Set<Object> states=Set.of();private final ChefWorkplaceHooks hooks;private final ChefPoiIndex index=new ChefPoiIndex();
    public final Function<Object,Object> typeCallback=state->states.contains(state)?Optional.of(ChefRegistry.stove):null;
    public final Function<Object,Boolean> hasCallback=state->states.contains(state)?Boolean.TRUE:null;
    public final BiFunction<Object,Object,Boolean> matchCallback;
    public final Function<Object,Object> statesCallback;
    public ChefWorkplaces(JavaPlugin plugin){this.plugin=plugin;ChefRegistry.loadExisting();try{stove=Class.forName("net.minecraft.core.Holder").getMethod("value").invoke(ChefRegistry.stove);}catch(ReflectiveOperationException error){throw new IllegalStateException(error);}matchCallback=(type,state)->type==stove?states.contains(state):null;statesCallback=type->type==stove?states:null;hooks=new ChefWorkplaceHooks();}
    @EventHandler public void reload(CraftEngineReloadEvent event){
        Set<Object> next=Collections.newSetFromMap(new IdentityHashMap<>());var kitchen=plugin.getServer().getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
        if(kitchen!=null&&kitchen.isEnabled()){var block=CraftEngineBlocks.byId(Key.of("kaleidoscopecookery:stove"));if(block!=null)for(var state:block.getPossibleStates(new CompoundTag()))next.add(state.customBlockState().minecraftState());}
        states=Collections.unmodifiableSet(next);plugin.getLogger().info("Chef stove native states="+states.size()+"; missing POIs repaired on loaded chunks and chunk load");
        if(!states.isEmpty())for(World world:Bukkit.getWorlds())for(var chunk:world.getLoadedChunks())schedule(world,chunk.getX(),chunk.getZ());
    }
    private void schedule(World world,int x,int z){Bukkit.getRegionScheduler().execute(plugin,world,x,z,()->{if(plugin.isEnabled())repair(world,x,z);});}
    @EventHandler public void load(ChunkLoadEvent event){if(!states.isEmpty())schedule(event.getWorld(),event.getChunk().getX(),event.getChunk().getZ());}
    public int repair(World world,int x,int z){return index.repair(world,x,z,states);}
    @Override public void close(){states=Set.of();HandlerList.unregisterAll(this);hooks.close();}
}
