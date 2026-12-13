package ict.minesunshineone.chinesefood.entity;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import java.util.EnumSet;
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
    private volatile boolean closed;

    public CandiedSkewerTempt(JavaPlugin plugin) {
        this.plugin = plugin;
        this.goalKey = GoalKey.of(Creature.class, new NamespacedKey(plugin, "candied_golden_apple_tempt"));
    }

    public void attachLoaded() {
        for (World world : Bukkit.getWorlds()) {
            for (Creature mob : world.getEntitiesByClass(Creature.class)) {
                if (isFriendly(mob)) {
                    SafeScheduler.runEntity(this.plugin, mob, () -> attach(mob));
                }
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
        if (this.closed || !this.plugin.isEnabled() || !mob.isValid() || !Bukkit.isOwnedByCurrentRegion(mob)) {
            return;
        }
        if (!Bukkit.getMobGoals().hasGoal(mob, this.goalKey)) {
            Bukkit.getMobGoals().addGoal(mob, PRIORITY, new TemptGoal(mob));
        }
    }

    @Override
    public void close() {
        this.closed = true;
        for (World world : Bukkit.getWorlds()) {
            for (Creature mob : world.getEntitiesByClass(Creature.class)) {
                if (Bukkit.isOwnedByCurrentRegion(mob)) {
                    Bukkit.getMobGoals().removeGoal(mob, this.goalKey);
                }
            }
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
            if (!this.mob.isValid() || !Bukkit.isOwnedByCurrentRegion(this.mob)) {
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
            if (this.target == null || !this.mob.isValid() || !Bukkit.isOwnedByCurrentRegion(this.mob)) {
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
            if (this.target == null || !Bukkit.isOwnedByCurrentRegion(this.target)) {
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
            if (this.mob.isValid() && Bukkit.isOwnedByCurrentRegion(this.mob)) {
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
            for (Player player : this.mob.getLocation().getNearbyPlayers(TEMPT_RANGE)) {
                if (!Bukkit.isOwnedByCurrentRegion(player) || !isHoldingSkewer(player)) {
                    continue;
                }
                double distSq = this.mob.getLocation().distanceSquared(player.getLocation());
                if (distSq <= bestDistSq) {
                    bestDistSq = distSq;
                    nearest = player;
                }
            }
            return nearest;
        }
    }
}
