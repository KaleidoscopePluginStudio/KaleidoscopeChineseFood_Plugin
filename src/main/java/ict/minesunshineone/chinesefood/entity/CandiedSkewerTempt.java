package ict.minesunshineone.chinesefood.entity;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.lang.ref.WeakReference;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.effect.EffectEntities;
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
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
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
    private static final double SPEED = 1.0;
    private static final int PRIORITY = 3;
    private static final int CALM_DOWN_TICKS = 100;

    private final JavaPlugin plugin;
    private final GoalKey<Creature> goalKey;
    // The mob owns its goal. Do not keep unloaded mobs alive just for disable cleanup.
    private final Map<Creature, WeakReference<TemptGoal>> installed = new WeakHashMap<>();
    private final Set<UUID> holders = ConcurrentHashMap.newKeySet();
    private volatile ScheduledTask holderSweep;
    private volatile boolean closed;

    public CandiedSkewerTempt(JavaPlugin plugin) {
        this.plugin = plugin;
        this.goalKey = GoalKey.of(Creature.class, new NamespacedKey(plugin, "candied_golden_apple_tempt"));
    }

    public void attachLoaded() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            SafeScheduler.runEntityOrNow(this.plugin, player, () -> refreshHolder(player));
        }
        this.holderSweep = SafeScheduler.runGlobalAtFixedRate(this.plugin, task -> {
            if (this.closed) {
                task.cancel();
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                SafeScheduler.runEntity(this.plugin, player, () -> refreshHolder(player));
            }
        }, 20L, 20L);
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

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        refreshHolder(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.holders.remove(event.getPlayer().getUniqueId());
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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            scheduleHolderRefresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            scheduleHolderRefresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            scheduleHolderRefresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        scheduleHolderRefresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        scheduleHolderRefresh(event.getPlayer());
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
        this.holders.remove(event.getPlayer().getUniqueId());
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
            this.holders.remove(player.getUniqueId());
            return;
        }
        refreshHolder(player, equipment.getItemInMainHand(), equipment.getItemInOffHand());
    }

    private void refreshHolder(Player player, ItemStack main, ItemStack off) {
        if (this.closed || player == null) {
            return;
        }
        if (!player.isOnline() || !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            this.holders.remove(player.getUniqueId());
            return;
        }
        if (isSkewer(main) || isSkewer(off)) {
            this.holders.add(player.getUniqueId());
        } else {
            this.holders.remove(player.getUniqueId());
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
        ScheduledTask sweep = this.holderSweep;
        this.holderSweep = null;
        if (sweep != null) {
            sweep.cancel();
        }
        this.holders.clear();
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

    private final class TemptGoal implements Goal<Creature> {
        private final Creature mob;
        private Player target;
        private int calmDown;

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
            if (CandiedSkewerTempt.this.holders.isEmpty()) {
                return false;
            }
            if (!Bukkit.isOwnedByCurrentRegion(this.mob) || !this.mob.isValid()) {
                return false;
            }
            this.target = findNearestPlayer();
            return this.target != null;
        }

        @Override
        public boolean shouldStayActive() {
            if (CandiedSkewerTempt.this.closed || !CandiedSkewerTempt.this.plugin.isEnabled()) {
                return false;
            }
            if (this.target == null || !Bukkit.isOwnedByCurrentRegion(this.mob) || !this.mob.isValid()) {
                return false;
            }
            if (!Bukkit.isOwnedByCurrentRegion(this.target) || !isHoldingSkewer(this.target)) {
                return false;
            }
            if (!this.mob.getWorld().equals(this.target.getWorld())) {
                return false;
            }
            return this.mob.getLocation().distanceSquared(this.target.getLocation()) <= TEMPT_RANGE_SQ;
        }

        @Override
        public void tick() {
            if (this.target == null || !Bukkit.isOwnedByCurrentRegion(this.mob)
                    || !Bukkit.isOwnedByCurrentRegion(this.target) || this.mob.getWorld() != this.target.getWorld()) {
                return;
            }
            this.mob.lookAt(this.target);
            if (this.mob.getLocation().distanceSquared(this.target.getLocation()) < STOP_DISTANCE_SQ) {
                this.mob.getPathfinder().stopPathfinding();
            } else {
                this.mob.getPathfinder().moveTo(this.target, SPEED);
            }
        }

        @Override
        public void stop() {
            this.target = null;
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

        private Player findNearestPlayer() {
            Player nearest = null;
            double bestDistSq = TEMPT_RANGE_SQ;
            var at = this.mob.getLocation();
            var players = Bukkit.isOwnedByCurrentRegion(at, 1) ? at.getNearbyPlayers(TEMPT_RANGE)
                    : EffectEntities.nearbyOwned(this.mob, org.bukkit.util.BoundingBox.of(at, TEMPT_RANGE, TEMPT_RANGE, TEMPT_RANGE), Player.class);
            for (Player player : players) {
                if (!Bukkit.isOwnedByCurrentRegion(player) || !isHoldingSkewer(player)) {
                    continue;
                }
                double distSq = at.distanceSquared(player.getLocation());
                if (distSq <= bestDistSq) {
                    bestDistSq = distSq;
                    nearest = player;
                }
            }
            return nearest;
        }
    }
}
