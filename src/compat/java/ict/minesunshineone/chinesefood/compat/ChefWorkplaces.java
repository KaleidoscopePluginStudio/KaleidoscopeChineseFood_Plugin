package ict.minesunshineone.chinesefood.compat;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Optional;
import java.util.Set;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Native POI lookups use an immutable CE-state snapshot; no villager or world polling. */
public final class ChefWorkplaces implements Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final Object stove;
    private volatile Set<Object> states = Set.of();
    private final ChefWorkplaceHooks hooks;
    private final ChefPoiIndex index = new ChefPoiIndex();

    public ChefWorkplaces(JavaPlugin plugin) {
        this.plugin = plugin;
        ChefRegistryCompat.loadExisting();
        this.stove = ChefRegistryCompat.stoveHolder().value();
        this.hooks = new ChefWorkplaceHooks(
                state -> this.plugin.isEnabled() && this.states.contains(state) ? Optional.of(ChefRegistryCompat.stoveHolder()) : null,
                state -> this.plugin.isEnabled() && this.states.contains(state) ? Boolean.TRUE : null,
                (type, state) -> this.plugin.isEnabled() && type == this.stove ? this.states.contains(state) : null,
                type -> this.plugin.isEnabled() && type == this.stove ? this.states : null);
    }

    @EventHandler
    public void reload(CraftEngineReloadEvent event) {
        Set<Object> next = Collections.newSetFromMap(new IdentityHashMap<>());
        Plugin kitchen = this.plugin.getServer().getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
        if (kitchen != null && kitchen.isEnabled()) {
            BlockDefinition block = CraftEngineBlocks.byId(Key.of("kaleidoscopecookery:stove"));
            if (block != null) {
                for (ImmutableBlockState state : block.getPossibleStates(new CompoundTag())) {
                    next.add(state.customBlockState().minecraftState());
                }
            }
        }
        this.states = Collections.unmodifiableSet(next);
        this.hooks.setActive(!this.states.isEmpty());
        this.plugin.getLogger().info("Chef stove native states=" + this.states.size()
                + "; missing POIs repaired on loaded chunks and chunk load");
        if (!this.states.isEmpty()) {
            for (World world : Bukkit.getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    schedule(world, chunk.getX(), chunk.getZ());
                }
            }
        }
    }

    private void schedule(World world, int x, int z) {
        Bukkit.getRegionScheduler().execute(this.plugin, world, x, z, () -> {
            if (this.plugin.isEnabled()) {
                repair(world, x, z);
            }
        });
    }

    @EventHandler
    public void load(ChunkLoadEvent event) {
        if (this.states.isEmpty() || !this.plugin.isEnabled()) {
            return;
        }
        World world = event.getWorld();
        int x = event.getChunk().getX();
        int z = event.getChunk().getZ();
        if (Bukkit.isOwnedByCurrentRegion(world, x, z)) {
            repair(world, x, z);
        } else {
            schedule(world, x, z);
        }
    }

    public int repair(World world, int x, int z) {
        return this.index.repair(world, x, z, this.states);
    }

    @Override
    public void close() {
        this.states = Set.of();
        HandlerList.unregisterAll(this);
        this.hooks.close();
    }
}
