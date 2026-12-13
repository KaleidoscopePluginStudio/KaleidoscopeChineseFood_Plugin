package ict.minesunshineone.chinesefood.entity;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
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
import org.bukkit.event.Listener;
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
    private final Set<TemptGoal> installed = Collections.newSetFromMap(new WeakHashMap<>());
    private volatile boolean closed;

    public CandiedSkewerTempt(JavaPlugin plugin) {
        this.plugin = plugin;
        this.goalKey = GoalKey.of(Creature.class, new NamespacedKey(plugin, "candied_golden_apple_tempt"));
    }

    public void attachLoaded() {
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
        var goals = Bukkit.getMobGoals();
        var existing = goals.getGoal(mob, this.goalKey);
        synchronized (this.installed) {
            if (this.closed || (existing != null && this.installed.contains(existing))) return;
        }
        // A previous plugin instance may still have a pending owner-thread cleanup.
        if (existing != null) goals.removeGoal(mob, existing);
        TemptGoal goal = new TemptGoal(mob);
        goals.addGoal(mob, PRIORITY, goal);
        synchronized (this.installed) {
            if (!this.closed) {
                this.installed.add(goal);
                return;
            }
        }
        goals.removeGoal(mob, goal);
    }

    @Override
    public void close() {
        List<TemptGoal> snapshot;
        synchronized (this.installed) {
            this.closed = true;
            snapshot = List.copyOf(this.installed);
            this.installed.clear();
        }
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

    private static boolean isHoldingSkewer(Player player) {
        if (player == null || !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        EntityEquipment equipment = player.getEquipment();
        if (equipment == null) {
            return false;
        }
        ItemStack main = equipment.getItemInMainHand();
        if (ITEM_ID.equals(Items.id(main))) {
            return true;
        }
        ItemStack off = equipment.getItemInOffHand();
        return ITEM_ID.equals(Items.id(off));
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
