package ict.minesunshineone.chinesefood.effect;

import ict.minesunshineone.addons.effect.LivingEffects;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import ict.minesunshineone.kaleidoscope.effect.TrackedLivingEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class LavaSwimEffects extends LivingEffects {
    public static final String ID = "kaleidoscope_chinesefood:lava_swim";
    private static final double MOVING_SQUARED = 0.001;
    private final Set<UUID> users = ConcurrentHashMap.newKeySet();
    private final TrackedLivingEffect tracked;

    public LavaSwimEffects(KaleidoscopeChineseFoodPlugin plugin) {
        super(plugin, plugin.namespace());
        this.tracked = new TrackedLivingEffect(plugin, "lava_swim_prediction/tracked_v1");
    }

    @Override protected void beforeRestore(LivingEntity actor) { ict.minesunshineone.addons.effect.KitchenEffectMigration.migrate(actor); }
    @Override protected Set<String> supported() { return Set.of(ID); }
    @Override public String category(String id) { return ID.equals(id) ? "beneficial" : "unknown"; }
    @Override protected int effectColor(String id) { return ID.equals(id) ? 16737792 : -1; }
    @Override public void start() { tracked.start(); super.start(); }
    @Override public void close() { try { tracked.close(); } finally { super.close(); } }
    @Override protected void changed(LivingEntity actor) {
        boolean active = has(actor, ID);
        if (active) users.add(actor.getUniqueId()); else users.remove(actor.getUniqueId());
        tracked.update(actor, active);
    }
    @Override protected void departed(LivingEntity actor) { users.remove(actor.getUniqueId()); tracked.departed(actor); }
    public boolean needed() { return !users.isEmpty(); }

    @Override protected void tick(LivingEntity actor, int tick) {
        // Active lava-swimming forces isInLava=false; the original extinguishing branch can never run.
    }

    public Object nativeOverride(Object rawActor, String method) {
        Entity nativeActor = (Entity) rawActor;
        if (!users.contains(nativeActor.getUUID())) return null;
        if (method.equals("isInLava")) return false;
        if (!(nativeActor.getBukkitEntity() instanceof LivingEntity actor) || !Bukkit.isOwnedByCurrentRegion(actor)) return null;
        Location location = actor.getLocation();
        if (!Bukkit.isOwnedByCurrentRegion(location) || !actor.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return null;
        Level world = nativeActor.level();
        BlockPos pos = nativeActor.blockPosition();
        FluidState fluid = world.getFluidState(pos);
        if (!fluid.is(FluidTags.LAVA)) return null;
        return switch (method) {
            case "isInWater" -> true;
            case "isSwimming" -> moving(nativeActor, actor);
            case "getFluidHeight" -> (double) fluid.getHeight(world, pos);
            case "tick" -> { actor.setFallDistance(0); yield null; }
            default -> throw new IllegalArgumentException("Unknown lava swimming hook: " + method);
        };
    }

    private boolean moving(Entity nativeActor, LivingEntity actor) {
        if (actor.getVelocity().lengthSquared() > MOVING_SQUARED) return true;
        // For a connected ServerPlayer, client-owned motion can move the player while
        // server delta movement stays almost zero. Use the last accepted displacement,
        // not the requested input or target position. The network handler clears it
        // when no movement arrives; mounting must not borrow the vehicle's motion.
        return nativeActor instanceof ServerPlayer player && !actor.isInsideVehicle()
                && player.getKnownMovement().lengthSqr() > MOVING_SQUARED;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (!has(event.getEntity().getUniqueId(), ID)) return;
        var type = event.getDamageSource().getDamageType();
        if (type.equals(DamageType.LAVA) || type.equals(DamageType.IN_FIRE) || type.equals(DamageType.ON_FIRE)) event.setCancelled(true);
    }
}
