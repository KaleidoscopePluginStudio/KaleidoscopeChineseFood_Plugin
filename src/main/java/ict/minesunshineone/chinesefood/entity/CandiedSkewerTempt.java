package ict.minesunshineone.chinesefood.entity;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.lang.ref.WeakReference;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kaleidoscope.lib.util.ChunkIndexedRegistry;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Ports upstream FriendlyMobTemptEvents (1.2.1): friendly PathfinderMobs follow players holding
 * candied_golden_apple_skewer at speed 1.0 within 10 blocks. Pure Paper API, Folia region-safe.
 */
public final class CandiedSkewerTempt implements Listener, AutoCloseable {
    public static final String ITEM_ID = "kaleidoscope_chinesefood:candied_golden_apple_skewer";
    private static final double TEMPT_RANGE = 10.0;
    private static final double TEMPT_RANGE_SQ = TEMPT_RANGE * TEMPT_RANGE;
    private static final double STOP_DISTANCE_SQ = 6.25;
    private static final int REPATH_INTERVAL = 4;
    private static final double SPEED = 1.0;
    private static final int PRIORITY = 3;
    private static final int CALM_DOWN_TICKS = 100;
    // Spatial snapshots contain only UUIDs, never disconnected players or world references.
    private static final class Holder {
        final Player player;
        final UUID id, world;
        final int entityId, cx, cz;
        private int checkedAt;
        private boolean verified;

        Holder(Player player, UUID id, UUID world, int entityId, int cx, int cz) {
            this.player = player;
            this.id = id;
            this.world = world;
            this.entityId = entityId;
            this.cx = cx;
            this.cz = cz;
        }

        // Called only by the player's owning region. Do not decode the same held item once per mob.
        boolean holding() {
            int tick = player.getTicksLived();
            if (verified && checkedAt == tick) return true;
            checkedAt = tick;
            return verified = isHoldingSkewer(player);
        }
    }

    private final JavaPlugin plugin;
    private final GoalKey<Creature> goalKey;
    // The mob owns its goal. Do not keep unloaded mobs alive just for disable cleanup.
    private final Map<Creature, WeakReference<TemptGoal>> installed = new WeakHashMap<>();
    private final ConcurrentHashMap<UUID, Holder> holders = new ConcurrentHashMap<>();
    private final ChunkIndexedRegistry<UUID> nearby = new ChunkIndexedRegistry<>();
    private volatile ScheduledTask positionSyncTask;
    private volatile boolean closed;

    public CandiedSkewerTempt(JavaPlugin plugin) {
        this.plugin = plugin;
        this.goalKey = GoalKey.of(Creature.class, new NamespacedKey(plugin, "candied_golden_apple_tempt"));
    }

    public void attachLoaded() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            SafeScheduler.runEntityOrNow(this.plugin, player, () -> refreshHolder(player));
        }
        // Only active holders need a periodic position and equipment check.
        this.positionSyncTask = SafeScheduler.runGlobalAtFixedRate(this.plugin, task -> {
            if (this.closed) {
                task.cancel();
                return;
            }
            if (this.holders.isEmpty()) {
                return;
            }
            for (Holder entry : this.holders.values()) {
                // Only the entity thread may inspect equipment, validity or position. A task for an old
                // session must never evict a player who has already rejoined with the same UUID.
                if (!SafeScheduler.runEntity(this.plugin, entry.player, () -> {
                    if (holders.get(entry.id) == entry) refreshHolder(entry.player);
                }, () -> removeIfCurrent(entry))) removeIfCurrent(entry);
            }
        }, 4L, 4L);
        for (World world : Bukkit.getWorlds()) {
            for (var chunk : world.getLoadedChunks()) {
                int x = chunk.getX(), z = chunk.getZ();
                SafeScheduler.runRegion(this.plugin, world, x, z, () -> {
                    if (this.closed || !world.isChunkLoaded(x, z)) return;
                    var loaded = world.getChunkAt(x, z, false);
                    if (!loaded.isEntitiesLoaded()) return;
                    for (Entity entity : loaded.getEntities()) {
                        if (entity instanceof Creature mob && isFriendly(mob)) attach(mob);
                    }
                });
            }
        }
    }

    private void addOrUpdateHolder(Player player) {
        UUID id = player.getUniqueId();
        World world = player.getWorld();
        int cx = (int) Math.floor(player.getX()) >> 4, cz = (int) Math.floor(player.getZ()) >> 4;
        Holder previous = holders.get(id);
        if (previous != null && previous.player == player && previous.world.equals(world.getUID())
                && previous.cx == cx && previous.cz == cz) {
            previous.verified = false;
            return;
        }
        Holder next = new Holder(player, id, world.getUID(), player.getEntityId(), cx, cz);
        synchronized (nearby) {
            if (closed) return;
            previous = holders.put(id, next);
            if (previous != null && (!previous.world.equals(next.world) || previous.entityId != next.entityId)) {
                nearby.remove(previous.world, previous.entityId);
            }
            nearby.put(world, next.entityId, cx, cz, id);
        }
    }

    private void removeHolder(Player player) {
        Holder entry = holders.get(player.getUniqueId());
        if (entry != null && entry.player == player) removeIfCurrent(entry);
    }

    private void removeIfCurrent(Holder entry) {
        synchronized (nearby) {
            if (holders.get(entry.id) != entry) return;
            holders.remove(entry.id);
            nearby.remove(entry.world, entry.entityId);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        refreshHolder(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        removeHolder(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        refreshHolder(player, player.getInventory().getItem(event.getNewSlot()), player.getInventory().getItemInOffHand());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        refreshHolder(event.getPlayer(), event.getMainHandItem(), event.getOffHandItem());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSlotChange(PlayerInventorySlotChangeEvent event) {
        Player player = event.getPlayer();
        int slot = event.getSlot();
        int heldSlot = player.getInventory().getHeldItemSlot();
        if (slot == heldSlot || slot == 40) {
            refreshHolder(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        scheduleHolderRefresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        scheduleHolderRefresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        scheduleHolderRefresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        removeHolder(event.getPlayer());
    }

    private void scheduleHolderRefresh(Player player) {
        if (!this.closed && this.plugin.isEnabled()) {
            SafeScheduler.runEntity(this.plugin, player, () -> refreshHolder(player));
        }
    }

    private void refreshHolder(Player player) {
        if (this.closed || player == null || !Bukkit.isOwnedByCurrentRegion(player)) {
            return;
        }
        EntityEquipment equipment = player.getEquipment();
        if (equipment == null) {
            removeHolder(player);
            return;
        }
        refreshHolder(player, equipment.getItemInMainHand(), equipment.getItemInOffHand());
    }

    private void refreshHolder(Player player, ItemStack main, ItemStack off) {
        if (this.closed || player == null) {
            return;
        }
        if (!player.isOnline() || !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            removeHolder(player);
            return;
        }
        if (isSkewer(main) || isSkewer(off)) {
            addOrUpdateHolder(player);
        } else {
            removeHolder(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityAdd(EntityAddToWorldEvent event) {
        if (this.closed || !this.plugin.isEnabled()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof Creature mob && isFriendly(mob) && Bukkit.isOwnedByCurrentRegion(mob)) {
            attach(mob);
        }
    }

    private void attach(Creature mob) {
        if (this.closed || !this.plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(mob) || !mob.isValid()) {
            return;
        }
        TemptGoal goal = new TemptGoal(mob);
        WeakReference<TemptGoal> previous;
        synchronized (this.installed) {
            if (this.closed) {
                return;
            }
            previous = this.installed.put(mob, new WeakReference<>(goal));
        }
        var goals = Bukkit.getMobGoals();
        // MobGoals#getGoal wraps every goal of the mob, which throws for mobs and goals that other plugins implement natively.
        // A known mob may still come without the goal: after changing the world it is the same Bukkit entity with new goals.
        TemptGoal old = previous == null ? null : previous.get();
        if (old != null) goals.removeGoal(mob, old);
        goals.addGoal(mob, PRIORITY, goal);
    }

    @Override
    public void close() {
        List<TemptGoal> snapshot;
        synchronized (this.installed) {
            this.closed = true;
            snapshot = this.installed.values().stream().map(WeakReference::get).filter(Objects::nonNull).toList();
            this.installed.clear();
        }
        ScheduledTask syncTask = this.positionSyncTask;
        this.positionSyncTask = null;
        if (syncTask != null) {
            syncTask.cancel();
        }
        synchronized (nearby) {
            holders.clear();
            nearby.clear();
        }
        HandlerList.unregisterAll(this);
        if (Bukkit.isStopping()) return;
        var host = Bukkit.getPluginManager().getPlugin("CraftEngine");
        for (TemptGoal goal : snapshot) {
            Runnable remove = () -> {
                if (goal.mob.isValid()) Bukkit.getMobGoals().removeGoal(goal.mob, goal);
            };
            if (Bukkit.isOwnedByCurrentRegion(goal.mob)) remove.run();
            else SafeScheduler.runEntity(host, goal.mob, remove);
        }
    }

    private static boolean isFriendly(Creature mob) {
        return !(mob instanceof Enemy);
    }

    private static boolean isSkewer(ItemStack stack) {
        return stack != null && !stack.isEmpty() && ITEM_ID.equals(Items.id(stack));
    }

    private static boolean isHoldingSkewer(Player player) {
        if (player == null || !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        EntityEquipment equipment = player.getEquipment();
        if (equipment == null) {
            return false;
        }
        return isSkewer(equipment.getItemInMainHand()) || isSkewer(equipment.getItemInOffHand());
    }

    private static double distanceSquared(Entity a, Entity b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private final class TemptGoal implements Goal<Creature>, Consumer<UUID> {
        private final Creature mob;
        private Player target;
        private int calmDown;
        private int repathCooldown;
        private double bestDistSq;

        private TemptGoal(Creature mob) {
            this.mob = mob;
        }

        @Override
        public boolean shouldActivate() {
            if (CandiedSkewerTempt.this.closed || !CandiedSkewerTempt.this.plugin.isEnabled()) {
                return false;
            }
            if (this.calmDown > 0) {
                this.calmDown--;
                return false;
            }
            if (nearby.isEmpty() || !Bukkit.isOwnedByCurrentRegion(mob) || !mob.isValid()) return false;
            target = null;
            bestDistSq = TEMPT_RANGE_SQ;
            // Ten blocks fit in the center chunk and its eight neighbours. Reuse the goal as the visitor.
            nearby.forEachInChunkRange(mob.getWorld(), (int) Math.floor(mob.getX()) >> 4,
                    (int) Math.floor(mob.getZ()) >> 4, 1, this);
            repathCooldown = 0;
            return target != null;
        }

        @Override
        public void accept(UUID id) {
            Holder entry = holders.get(id);
            if (entry == null || !Bukkit.isOwnedByCurrentRegion(entry.player)
                    || entry.player.getWorld() != mob.getWorld()) return;
            double distance = distanceSquared(mob, entry.player);
            if (distance <= bestDistSq && entry.holding()) {
                bestDistSq = distance;
                target = entry.player;
            }
        }

        @Override
        public boolean shouldStayActive() {
            if (CandiedSkewerTempt.this.closed || !CandiedSkewerTempt.this.plugin.isEnabled()) {
                return false;
            }
            if (this.target == null || !Bukkit.isOwnedByCurrentRegion(this.mob) || !this.mob.isValid()) {
                return false;
            }
            if (!Bukkit.isOwnedByCurrentRegion(this.target)) return false;
            Holder current = holders.get(this.target.getUniqueId());
            if (current == null || current.player != this.target || !current.holding()
                    || !this.target.isValid() || this.target.isDead()
                    || this.target.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
            if (!this.mob.getWorld().equals(this.target.getWorld())) {
                return false;
            }
            return distanceSquared(this.mob, this.target) <= TEMPT_RANGE_SQ;
        }

        @Override
        public void tick() {
            if (this.target == null || !Bukkit.isOwnedByCurrentRegion(this.mob)
                    || !Bukkit.isOwnedByCurrentRegion(this.target) || this.mob.getWorld() != this.target.getWorld()) {
                return;
            }
            this.mob.lookAt(this.target);
            if (distanceSquared(this.mob, this.target) < STOP_DISTANCE_SQ) {
                this.mob.getPathfinder().stopPathfinding();
                this.repathCooldown = 0;
                return;
            }
            if (--this.repathCooldown <= 0) {
                this.repathCooldown = REPATH_INTERVAL;
                this.mob.getPathfinder().moveTo(this.target, SPEED);
            }
        }

        @Override
        public void stop() {
            this.target = null;
            this.repathCooldown = 0;
            if (Bukkit.isOwnedByCurrentRegion(this.mob) && this.mob.isValid()) {
                this.mob.getPathfinder().stopPathfinding();
            }
            this.calmDown = CALM_DOWN_TICKS;
        }

        @Override
        public GoalKey<Creature> getKey() {
            return CandiedSkewerTempt.this.goalKey;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.MOVE, GoalType.LOOK);
        }
    }
}
