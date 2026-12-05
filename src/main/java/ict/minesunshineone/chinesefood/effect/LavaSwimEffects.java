package ict.minesunshineone.chinesefood.effect;

import ict.minesunshineone.addons.effect.LivingEffects;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import ict.minesunshineone.kaleidoscope.effect.TrackedLivingEffect;
import org.bukkit.Bukkit;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class LavaSwimEffects extends LivingEffects {
    public static final String ID = "kaleidoscope_chinesefood:lava_swim";
    private static final double MOVING_SQUARED = 0.001;
    private final Set<UUID> users = ConcurrentHashMap.newKeySet();
    private final Method position, level, fluidAt, isFluidTag, height, knownMovement, lengthSquared;
    private final Class<?> serverPlayer;
    private final Object lava;
    private final TrackedLivingEffect tracked;

    public LavaSwimEffects(KaleidoscopeChineseFoodPlugin plugin) {
        super(plugin, plugin.namespace());
        tracked = new TrackedLivingEffect(plugin, "lava_swim_prediction/tracked_v1");
        try {
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity"), pos = Class.forName("net.minecraft.core.BlockPos");
            Class<?> fluid = Class.forName("net.minecraft.world.level.material.FluidState"), getter = Class.forName("net.minecraft.world.level.BlockGetter");
            position = entity.getMethod("blockPosition"); level = entity.getMethod("level");
            fluidAt = getter.getMethod("getFluidState", pos);
            isFluidTag = fluid.getMethod("is", Class.forName("net.minecraft.tags.TagKey"));
            height = fluid.getMethod("getHeight", getter, pos);
            lava = Class.forName("net.minecraft.tags.FluidTags").getField("LAVA").get(null);
            serverPlayer = Class.forName("net.minecraft.server.level.ServerPlayer");
            knownMovement = serverPlayer.getMethod("getKnownMovement");
            lengthSquared = knownMovement.getReturnType().getMethod("lengthSqr");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native lava swimming API changed", error); }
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

    public Object nativeOverride(Object nativeActor, String method) {
        try {
            if (!users.contains(net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getUUID(nativeActor))) return null;
            if (method.equals("isInLava")) return false;
            if (!(net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getBukkitEntity(nativeActor) instanceof LivingEntity actor) || !Bukkit.isOwnedByCurrentRegion(actor)) return null;
            var location = actor.getLocation();
            if (!Bukkit.isOwnedByCurrentRegion(location) || !actor.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return null;
            Object world = level.invoke(nativeActor), pos = position.invoke(nativeActor), fluid = fluidAt.invoke(world, pos);
            if (!(boolean) isFluidTag.invoke(fluid, lava)) return null;
            return switch (method) {
                case "isInWater" -> true;
                case "isSwimming" -> moving(nativeActor, actor);
                case "getFluidHeight" -> ((Number) height.invoke(fluid, world, pos)).doubleValue();
                case "tick" -> { actor.setFallDistance(0); yield null; }
                default -> throw new IllegalArgumentException("Unknown lava swimming hook: " + method);
            };
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot evaluate native lava swimming", error); }
    }

    private boolean moving(Object nativeActor, LivingEntity actor) throws ReflectiveOperationException {
        if (actor.getVelocity().lengthSquared() > MOVING_SQUARED) return true;
        // For a connected ServerPlayer, client-owned motion can move the player while
        // server delta movement stays almost zero. Use the last accepted displacement,
        // not the requested input or target position. The network handler clears it
        // when no movement arrives; mounting must not borrow the vehicle's motion.
        return serverPlayer.isInstance(nativeActor) && !actor.isInsideVehicle()
                && (double) lengthSquared.invoke(knownMovement.invoke(nativeActor)) > MOVING_SQUARED;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (!has(event.getEntity().getUniqueId(), ID)) return;
        var type = event.getDamageSource().getDamageType();
        if (type.equals(DamageType.LAVA) || type.equals(DamageType.IN_FIRE) || type.equals(DamageType.ON_FIRE)) event.setCancelled(true);
    }
}
