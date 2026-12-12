package ict.minesunshineone.chinesefood.block;

import com.destroystokyo.paper.event.player.PlayerSetSpawnEvent;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;

/** Native sleep checks and events with a narrow bridge for CE's non-vanilla block class. */
public final class StrawBedSleep implements Listener, AutoCloseable {
    private record Session(UUID player, Location head, Direction facing, Location before) { }

    private record Pos(UUID world, int x, int y, int z) { }

    private record BreakPolicy(UUID player, boolean drops) { }

    private final JavaPlugin plugin;
    private final CompatBridge.StrawBedService nativeBed;
    private final Map<UUID, Session> active = new ConcurrentHashMap<>();
    private final Map<Pos, Session> occupiedBeds = new ConcurrentHashMap<>();
    private final Map<Pos, BreakPolicy> breaks = new ConcurrentHashMap<>();
    private final ThreadLocal<Session> pending = new ThreadLocal<>();
    private volatile boolean closed;

    public StrawBedSleep(JavaPlugin plugin) {
        this.plugin = plugin;
        this.nativeBed = CompatBridge.get().strawBed();
    }

    public boolean hasSleepers() {
        return !this.active.isEmpty();
    }

    public boolean hasOrientation() {
        return hasSleepers() || this.pending.get() != null;
    }

    private static Pos key(Location at) {
        return new Pos(at.getWorld().getUID(), at.getBlockX(), at.getBlockY(), at.getBlockZ());
    }

    private boolean allowed(Player player, Location at) {
        return !this.closed
                && this.plugin.isEnabled()
                && Bukkit.isOwnedByCurrentRegion(player)
                && player.isValid()
                && !player.isDead()
                && player.getGameMode() != GameMode.SPECTATOR
                && player.getWorld() == at.getWorld()
                && StrawBedStructure.known(at)
                && BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, at);
    }

    public InteractionResult use(Player player, Object rawPlayer, Location at, ImmutableBlockState state) {
        if (this.pending.get() != null || player.isSleeping()
                || !StrawBedStructure.intact(at, state) || !allowed(player, at)) {
            return InteractionResult.FAIL;
        }
        Location head = StrawBedStructure.head(state) ? at : StrawBedStructure.other(at, state);
        ImmutableBlockState headState = StrawBedStructure.state(head);
        Location foot = StrawBedStructure.other(head, headState);
        if (!allowed(player, head) || !allowed(player, foot)) {
            return InteractionResult.FAIL;
        }
        Object level = BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        Object pos = LocationUtils.toBlockPos(new BlockPos(head.getBlockX(), head.getBlockY(), head.getBlockZ()));
        Object rule = this.nativeBed.rule(level, pos);
        if (this.nativeBed.destroyOnUse(rule)) {
            StrawBedStructure.consume(head);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
        if (headState.get(headState.<Boolean>getProperty("occupied"))) {
            boolean live = this.occupiedBeds.containsKey(key(head));
            if (!live) {
                for (Entity entity : head.getWorld().getNearbyEntities(new BoundingBox(
                        head.getBlockX() + 0.01, head.getY(), head.getBlockZ() + 0.01,
                        head.getBlockX() + 0.99, head.getY() + 1.0, head.getBlockZ() + 0.99))) {
                    if (entity instanceof Player other && Bukkit.isOwnedByCurrentRegion(other)
                            && other.isSleeping() && other.getBedLocation().getBlock().equals(head.getBlock())) {
                        live = true;
                        break;
                    }
                }
            }
            if (live) {
                player.sendActionBar(Component.translatable("block.minecraft.bed.occupied"));
                return InteractionResult.SUCCESS_AND_CANCEL;
            }
            occupied(head, false);
        }
        Session session = new Session(player.getUniqueId(), head.clone(), StrawBedStructure.facing(headState), player.getLocation());
        this.pending.set(session);
        try {
            Object result = this.nativeBed.sleep(rawPlayer, session.facing(), level, pos, rule);
            if (!this.nativeBed.succeeded(result)) {
                if (forget(session.player()) != null) {
                    occupied(head, false);
                }
                Component message = this.nativeBed.message(result);
                if (message != null) {
                    player.sendActionBar(message);
                }
            }
        } finally {
            this.pending.remove();
        }
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private static void occupied(Location at, boolean occupied) {
        ImmutableBlockState state = StrawBedStructure.state(at);
        if (!StrawBedStructure.intact(at, state)) {
            return;
        }
        Location other = StrawBedStructure.other(at, state);
        ImmutableBlockState paired = StrawBedStructure.state(other);
        try (AutoCloseable scope = StrawBedStructure.edit(at, other)) {
            CraftEngineBlocks.place(at, state.with(state.<Boolean>getProperty("occupied"), occupied), false);
            CraftEngineBlocks.place(other, paired.with(paired.<Boolean>getProperty("occupied"), occupied), false);
        } catch (RuntimeException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    public Boolean start(Object raw, Object pos) {
        Session session = this.pending.get();
        if (session == null || !EntityProxy.INSTANCE.getUUID(raw).equals(session.player())) {
            return null;
        }
        BlockPos target = LocationUtils.fromBlockPos(pos);
        if (target.x() != session.head().getBlockX()
                || target.y() != session.head().getBlockY()
                || target.z() != session.head().getBlockZ()) {
            return false;
        }
        Entity entity = EntityProxy.INSTANCE.getBukkitEntity(raw);
        if (!(entity instanceof Player actor) || !allowed(actor, session.head())
                || actor.getLocation().distanceSquared(session.before()) != 0) {
            return false;
        }
        ImmutableBlockState state = StrawBedStructure.state(session.head());
        if (!StrawBedStructure.intact(session.head(), state)
                || state.get(state.<Boolean>getProperty("occupied"))
                || !allowed(actor, StrawBedStructure.other(session.head(), state))) {
            return false;
        }
        try {
            occupied(session.head(), true);
            this.nativeBed.begin(raw, pos);
        } catch (RuntimeException | Error failure) {
            try {
                occupied(session.head(), false);
            } catch (RuntimeException | Error rollback) {
                failure.addSuppressed(rollback);
            }
            throw failure;
        }
        this.active.put(session.player(), session);
        this.occupiedBeds.put(key(session.head()), session);
        return true;
    }

    public Object orientation(Object raw) {
        UUID id = EntityProxy.INSTANCE.getUUID(raw);
        Session session = this.active.get(id);
        if (session == null) {
            session = this.pending.get();
            if (session == null || !session.player().equals(id)) {
                return null;
            }
        }
        return DirectionUtils.toNMSDirection(session.facing());
    }

    private Session session(Object raw) {
        UUID id = EntityProxy.INSTANCE.getUUID(raw);
        Session value = this.active.get(id);
        if (value == null) {
            value = this.pending.get();
            if (value == null || !value.player().equals(id)) {
                return null;
            }
        }
        return value;
    }

    private static boolean present(Session value) {
        ImmutableBlockState state = StrawBedStructure.state(value.head());
        return StrawBedStructure.intact(value.head(), state)
                && StrawBedStructure.head(state)
                && StrawBedStructure.facing(state) == value.facing()
                && state.get(state.<Boolean>getProperty("occupied"));
    }

    public Boolean valid(Object raw) {
        Session value = session(raw);
        return value == null ? null : present(value);
    }

    public Boolean position(Object raw, Object pos) {
        Session value = session(raw);
        if (value == null) {
            return null;
        }
        BlockPos target = LocationUtils.fromBlockPos(pos);
        if (target.x() != value.head().getBlockX()
                || target.y() != value.head().getBlockY()
                || target.z() != value.head().getBlockZ()
                || !present(value)) {
            return false;
        }
        this.nativeBed.position(raw, pos);
        return true;
    }

    public void tick(Object raw) {
        UUID id = EntityProxy.INSTANCE.getUUID(raw);
        Session session = this.active.get(id);
        if (session == null) {
            return;
        }
        if (!(EntityProxy.INSTANCE.getBukkitEntity(raw) instanceof Player actor)
                || !Bukkit.isOwnedByCurrentRegion(actor)) {
            return;
        }
        if (!actor.isSleeping()) {
            forget(id);
            occupied(session.head(), false);
            return;
        }
        ImmutableBlockState state = StrawBedStructure.state(session.head());
        Object level = BukkitAdaptor.adapt(actor.getWorld()).minecraftWorld();
        Object headPos = LocationUtils.toBlockPos(new BlockPos(
                session.head().getBlockX(), session.head().getBlockY(), session.head().getBlockZ()));
        if (!StrawBedStructure.intact(session.head(), state)
                || !state.get(state.<Boolean>getProperty("occupied"))
                || StrawBedStructure.facing(state) != session.facing()
                || !this.nativeBed.canSleep(this.nativeBed.rule(level, headPos), level)) {
            this.nativeBed.wake(raw);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void spawn(PlayerSetSpawnEvent event) {
        Session session = this.pending.get();
        if (session != null && session.player().equals(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void wake(PlayerBedLeaveEvent event) {
        Session session = forget(event.getPlayer().getUniqueId());
        if (session == null) {
            return;
        }
        ImmutableBlockState state = StrawBedStructure.state(session.head());
        if (StrawBedStructure.intact(session.head(), state)
                && StrawBedStructure.head(state)
                && StrawBedStructure.facing(state) == session.facing()
                && state.get(state.<Boolean>getProperty("occupied"))) {
            StrawBedStructure.consume(session.head());
            this.nativeBed.incrementSleepStat(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void quit(PlayerQuitEvent event) {
        Session session = forget(event.getPlayer().getUniqueId());
        if (session != null) {
            occupied(session.head(), false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(BlockBreakEvent event) {
        Location at = event.getBlock().getLocation();
        ImmutableBlockState state = StrawBedStructure.state(at);
        if (!StrawBedStructure.bed(state)) {
            return;
        }
        Location other = StrawBedStructure.other(at, state);
        if (!StrawBedStructure.known(other)
                || (StrawBedStructure.pair(state, StrawBedStructure.state(other))
                && !BukkitCraftEngine.instance().antiGriefProvider().test(event.getPlayer(), Flag.BREAK, other))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void breakPolicy(BlockBreakEvent event) {
        Location at = event.getBlock().getLocation();
        ImmutableBlockState state = StrawBedStructure.state(at);
        if (!StrawBedStructure.bed(state)) {
            return;
        }
        BreakPolicy policy = new BreakPolicy(
                event.getPlayer().getUniqueId(),
                event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE);
        Pos key = key(at);
        this.breaks.put(key, policy);
        event.getPlayer().getScheduler().run(this.plugin, task -> this.breaks.remove(key, policy), null);
    }

    public void destroyOther(Location at, ImmutableBlockState state, Object raw) {
        Entity actor = EntityProxy.INSTANCE.getBukkitEntity(raw);
        BreakPolicy policy = this.breaks.remove(key(at));
        boolean drops = actor instanceof Player player && player.getGameMode() != GameMode.CREATIVE;
        if (policy != null && actor.getUniqueId().equals(policy.player())) {
            drops = policy.drops();
        }
        StrawBedStructure.remove(at, state, drops);
    }

    private Session forget(UUID player) {
        Session session = this.active.remove(player);
        if (session != null) {
            this.occupiedBeds.remove(key(session.head()), session);
        }
        return session;
    }

    @Override
    public void close() {
        this.closed = true;
        this.active.clear();
        this.occupiedBeds.clear();
        this.breaks.clear();
        this.pending.remove();
    }
}
