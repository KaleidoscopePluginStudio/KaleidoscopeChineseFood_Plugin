package ict.minesunshineone.chinesefood.entity;

import net.kaleidoscope.lib.compat.PacketTransport;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import io.papermc.paper.event.player.PlayerUntrackEntityEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.plugin.user.BukkitServerPlayer;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Cod;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Vector3f;

/** Native cod owns gameplay. Two packet meshes cover the tracked body/tail. */
public final class CroakerProjection implements Listener, AutoCloseable {
    private static final Vector3f UNIT_SCALE = new Vector3f(1.0f);

    private final JavaPlugin plugin;
    private final CompatBridge.CroakerNativeService nativeCroaker;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private final Map<Integer, State> ids = new ConcurrentHashMap<>();
    private volatile Item[] models;
    private volatile boolean closed;
    private final AutoCloseable hooks;

    private final class State {
        final Cod fish;
        final Object raw;
        final int id;
        final ItemDisplaySlots display;
        final Map<UUID, Player> observers = new ConcurrentHashMap<>();
        final Location locBuf = new Location(null, 0, 0, 0);
        BlockPos anchor;
        volatile byte flags;
        volatile boolean removed;
        volatile boolean ready;
        int lastFrame = Integer.MIN_VALUE;
        int lastLightX = Integer.MIN_VALUE;
        int lastLightY = Integer.MIN_VALUE;
        int lastLightZ = Integer.MIN_VALUE;
        int lastSkyLight;
        int lastBlockLight;

        State(Cod fish) {
            this.fish = fish;
            this.raw = CraftEntityProxy.INSTANCE.getEntity(fish);
            this.id = fish.getEntityId();
            fish.getLocation(this.locBuf);
            this.anchor = new BlockPos(this.locBuf.getBlockX(), this.locBuf.getBlockY(), this.locBuf.getBlockZ());
            this.display = new ItemDisplaySlots(CroakerProjection.this.plugin, this.anchor, 2, 2.0f);
            boolean initialized = false;
            try {
                snapshot(true);
                initialized = true;
            } finally {
                if (!initialized) {
                    this.display.deactivate();
                }
            }
        }

        void snapshot(boolean force) {
            Item[] current = CroakerProjection.this.models;
            if (current == null || this.removed) {
                return;
            }
            byte previous = this.flags;
            this.flags = CroakerProjection.this.nativeCroaker.flags(this.raw);
            if ((this.flags & 0x20) != 0) {
                this.display.publish(Arrays.asList(null, null));
                this.ready = false;
                return;
            }
            if ((previous & 0x20) != 0) {
                force = true;
            }
            int age = this.fish.getTicksLived();
            if (!force && (age == this.lastFrame || (age & 1) != 0)) {
                return;
            }
            Location at = this.fish.getLocation(this.locBuf);
            if (Math.abs(at.getX() - this.anchor.x()) > 32
                    || Math.abs(at.getY() - this.anchor.y()) > 32
                    || Math.abs(at.getZ() - this.anchor.z()) > 32) {
                this.anchor = new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
                this.display.relocate(this.anchor);
            }
            int bx = at.getBlockX();
            int eyeY = (int) Math.floor(at.getY() + this.fish.getEyeHeight());
            int bz = at.getBlockZ();
            if (bx != this.lastLightX || eyeY != this.lastLightY || bz != this.lastLightZ) {
                Block light = at.getWorld().getBlockAt(bx, eyeY, bz);
                this.lastSkyLight = light.getLightFromSky();
                this.lastBlockLight = light.getLightFromBlocks();
                this.lastLightX = bx;
                this.lastLightY = eyeY;
                this.lastLightZ = bz;
            }
            int brightness = (this.lastSkyLight << 20) | (((this.flags & 1) != 0 ? 15 : this.lastBlockLight) << 4);
            CroakerPose.Frame pose = CroakerPose.at(
                    CroakerProjection.this.nativeCroaker.yaw(this.raw),
                    age,
                    this.fish.isInWater(),
                    CroakerProjection.this.nativeCroaker.death(this.raw));
            float px = (float) (at.getX() - this.anchor.x() - 0.5);
            float py = (float) (at.getY() - this.anchor.y() - 0.5);
            float pz = (float) (at.getZ() - this.anchor.z() - 0.5);
            this.display.publish(List.of(
                    new ItemDisplaySlots.Draw(
                            new ItemDisplaySlots.Appearance(current[0], UNIT_SCALE, pose.body(), (byte) 0, brightness),
                            new Vector3f(px, py, pz).add(pose.bodyOffset())),
                    new ItemDisplaySlots.Draw(
                            new ItemDisplaySlots.Appearance(current[1], UNIT_SCALE, pose.tail(), (byte) 0, brightness),
                            new Vector3f(px, py, pz).add(pose.tailOffset()))));
            this.lastFrame = age;
            this.ready = true;
        }
    }

    public CroakerProjection(JavaPlugin plugin) {
        this.plugin = plugin;
        this.nativeCroaker = CompatBridge.get().croakers();
        reloadModels();
        this.hooks = this.nativeCroaker.installHooks(
                () -> this.plugin.isEnabled() && available(),
                () -> this.plugin.isEnabled() && hasStates(),
                this::tick,
                this::metadata);
        syncHookActive();
        this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
    }

    public boolean hasStates() {
        return !this.closed && !this.ids.isEmpty();
    }

    public boolean available() {
        return !this.closed && this.models != null;
    }

    private void reloadModels() {
        Item body = Item.byId(Key.of("show:kaleidoscope_chinesefood/yellow_croaker/body"));
        Item tail = Item.byId(Key.of("show:kaleidoscope_chinesefood/yellow_croaker/tail"));
        this.models = body == null || body.isEmpty() || tail == null || tail.isEmpty() ? null : new Item[] {body, tail};
        if (this.models == null) {
            for (State state : new ArrayList<>(this.states.values())) {
                detach(state, true);
            }
        } else if (!this.closed && this.plugin.isEnabled()) {
            for (World world : Bukkit.getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    int x = chunk.getX();
                    int z = chunk.getZ();
                    Bukkit.getRegionScheduler().execute(this.plugin, world, x, z, () -> {
                        if (!available() || !world.isChunkLoaded(x, z) || !Bukkit.isOwnedByCurrentRegion(world, x, z)) {
                            return;
                        }
                        Chunk loaded = world.getChunkAt(x, z, false);
                        if (!loaded.isEntitiesLoaded()) {
                            return;
                        }
                        for (Entity entity : loaded.getEntities()) {
                            if (entity instanceof Cod fish && !fish.getTrackedBy().isEmpty()
                                    && YellowCroakers.isYellow(fish)) {
                                adopt(fish);
                            }
                        }
                    });
                }
            }
        }
        syncHookActive();
    }

    private void syncHookActive() {
        this.nativeCroaker.setProjectionActive(available() && !this.states.isEmpty());
    }

    @EventHandler
    public void reload(CraftEngineReloadEvent event) {
        reloadModels();
    }

    private State adopt(Cod fish) {
        if (!available() || !Bukkit.isOwnedByCurrentRegion(fish)
                || this.nativeCroaker.removed(CraftEntityProxy.INSTANCE.getEntity(fish))
                || !YellowCroakers.isYellow(fish)) {
            return null;
        }
        State old = this.states.get(fish.getUniqueId());
        if (old != null && old.fish == fish && !old.removed) {
            return old;
        }
        if (old != null) {
            detach(old, false);
        }
        State state = new State(fish);
        this.states.put(fish.getUniqueId(), state);
        this.ids.put(state.id, state);
        syncHookActive();
        for (Player viewer : fish.getTrackedBy()) {
            state.observers.put(viewer.getUniqueId(), viewer);
            show(state, viewer, true);
        }
        return state;
    }

    private void tick(Object raw) {
        if (!available()) {
            return;
        }
        try {
            Entity entity = EntityProxy.INSTANCE.getBukkitEntity(raw);
            if (!(entity instanceof Cod fish) || !Bukkit.isOwnedByCurrentRegion(fish)
                    || this.nativeCroaker.removed(raw)) {
                return;
            }
            State state = this.states.get(fish.getUniqueId());
            if (!YellowCroakers.isYellow(fish)) {
                if (state != null) {
                    detach(state, true);
                }
                return;
            }
            if (state == null) {
                if (fish.getTrackedBy().isEmpty()) {
                    return;
                }
                state = adopt(fish);
            }
            if (state != null && state.raw == raw && !state.removed) {
                state.snapshot(false);
            }
        } catch (RuntimeException error) {
            this.models = null;
            for (State state : new ArrayList<>(this.states.values())) {
                detach(state, true);
            }
            this.plugin.getLogger().log(Level.SEVERE,
                    "Cannot project yellow croaker; native cod restored until resource reload", error);
        }
    }

    private boolean metadata(Object packet, Object buffer) {
        int id = this.nativeCroaker.packetId(packet);
        State state = this.ids.get(id);
        if (state == null || state.removed || !state.ready || !available()) {
            return false;
        }
        List<Object> original = this.nativeCroaker.values(packet);
        List<Object> values = this.nativeCroaker.hidden(original, state.flags);
        if (values == original) {
            return false;
        }
        this.nativeCroaker.write(buffer, id, values);
        return true;
    }

    private void show(State state, Player viewer, boolean retry) {
        if (!available() || state.removed || state.observers.get(viewer.getUniqueId()) != viewer) {
            return;
        }
        BukkitServerPlayer player = BukkitAdaptor.adapt(viewer);
        if (player != null) {
            if (player.platformPlayer() != viewer) {
                if (removeObserver(state, viewer) && state.observers.isEmpty()) {
                    detach(state, false);
                }
                return;
            }
            state.display.show(player);
            PacketTransport.send(player, this.nativeCroaker.flagsPacket(state.id, state.flags));
        } else if (retry) {
            viewer.getScheduler().runDelayed(this.plugin, task -> show(state, viewer, false), null, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void track(PlayerTrackEntityEvent event) {
        if (!(event.getEntity() instanceof Cod fish) || !available()) {
            return;
        }
        Player viewer = event.getPlayer();
        Player online = Bukkit.getPlayer(viewer.getUniqueId());
        if (online != null && online != viewer) {
            return;
        }
        State state = this.states.get(fish.getUniqueId());
        if (state == null) {
            if (Bukkit.isOwnedByCurrentRegion(fish)) {
                state = adopt(fish);
            } else {
                SafeScheduler.runEntity(this.plugin, fish, () -> {
                    if (!available() || !fish.isValid() || !YellowCroakers.isYellow(fish)) {
                        return;
                    }
                    State adopted = this.states.get(fish.getUniqueId());
                    if (adopted == null) {
                        adopted = adopt(fish);
                    }
                    if (adopted != null && !adopted.removed && fish.getTrackedBy().contains(viewer)) {
                        Player currentOnline = Bukkit.getPlayer(viewer.getUniqueId());
                        if (currentOnline == viewer) {
                            adopted.observers.put(viewer.getUniqueId(), viewer);
                            show(adopted, viewer, true);
                        }
                    }
                });
                return;
            }
        }
        if (state != null) {
            state.observers.put(viewer.getUniqueId(), viewer);
            show(state, viewer, true);
        }
    }

    private boolean removeObserver(State state, Player viewer) {
        boolean[] removed = {false};
        state.observers.computeIfPresent(viewer.getUniqueId(), (id, current) -> {
            if (current != viewer) {
                return current;
            }
            removed[0] = true;
            return null;
        });
        return removed[0];
    }

    @EventHandler
    public void untrack(PlayerUntrackEntityEvent event) {
        State state = this.states.get(event.getEntity().getUniqueId());
        if (state != null && removeObserver(state, event.getPlayer())) {
            BukkitServerPlayer player = BukkitAdaptor.adapt(event.getPlayer());
            if (player != null && player.platformPlayer() == event.getPlayer()) {
                state.display.hide(player);
            }
            if (state.observers.isEmpty()) {
                detach(state, false);
            }
        }
    }

    @EventHandler
    public void removed(EntityRemoveFromWorldEvent event) {
        State state = this.states.get(event.getEntity().getUniqueId());
        if (state != null && state.fish == event.getEntity()) {
            detach(state, false);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        Player quitting = event.getPlayer();
        BukkitServerPlayer adapted = BukkitAdaptor.adapt(quitting);
        for (State state : this.states.values()) {
            if (removeObserver(state, quitting)) {
                if (adapted != null && adapted.platformPlayer() == quitting) {
                    state.display.hide(adapted);
                }
                if (state.observers.isEmpty()) {
                    detach(state, false);
                }
            }
        }
    }

    private void detach(State state, boolean restore) {
        if (!this.states.remove(state.fish.getUniqueId(), state)) {
            return;
        }
        this.ids.remove(state.id, state);
        syncHookActive();
        state.removed = true;
        state.display.deactivate();
        if (restore) {
            Object packet = this.nativeCroaker.flagsPacket(state.id, state.flags);
            for (Player viewer : state.observers.values()) {
                BukkitServerPlayer player = BukkitAdaptor.adapt(viewer);
                if (player != null) {
                    PacketTransport.send(player, packet);
                }
            }
        }
        state.observers.clear();
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        HandlerList.unregisterAll(this);
        try {
            this.hooks.close();
        } catch (Exception error) {
            throw new IllegalStateException("Cannot close croaker projection hooks", error);
        } finally {
            for (State state : new ArrayList<>(this.states.values())) {
                detach(state, true);
            }
        }
    }
}
