package ict.minesunshineone.chinesefood.item;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import ict.minesunshineone.chinesefood.block.FirecrackerEffects;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import net.kaleidoscope.lib.plugin.AddonPlugin;

public final class FirecrackerProjectiles {
    public static final NamespacedKey MARK = new NamespacedKey("kaleidoscope_chinesefood", "firecracker_projectile");
    private final AddonPlugin plugin;
    private final CompatBridge.FirecrackerService nativeFirecrackers;
    private final Set<UUID> launching = ConcurrentHashMap.newKeySet();

    public FirecrackerProjectiles(AddonPlugin plugin) {
        this.plugin = plugin;
        this.nativeFirecrackers = CompatBridge.get().firecrackers();
    }

    public boolean marked(Entity entity) {
        return entity instanceof Snowball
                && Byte.valueOf((byte) 1).equals(entity.getPersistentDataContainer().get(MARK, PersistentDataType.BYTE));
    }

    public boolean skipNativeHit(Object raw) {
        Entity entity = EntityProxy.INSTANCE.getBukkitEntity(raw);
        return Bukkit.isOwnedByCurrentRegion(entity) && marked(entity);
    }

    public boolean launch(Player actor, Object nativeActor, EquipmentSlot slot) {
        if (!this.plugin.isEnabled() || !ItemPolicy.special(FirecrackerEffects.ID) || !this.plugin.features().enabled("firecracker-throwing")
                || !Bukkit.isOwnedByCurrentRegion(actor) || !actor.isValid() || actor.isDead()
                || actor.getGameMode() == GameMode.SPECTATOR || !this.launching.add(actor.getUniqueId())) {
            return false;
        }
        try {
            ItemStack held = actor.getInventory().getItem(slot);
            if (!Items.id(held).equals(FirecrackerEffects.ID)) {
                return false;
            }
            ItemStack before = held.clone();
            Location origin = actor.getLocation();
            Location spawn = actor.getEyeLocation().subtract(0, 0.1, 0);
            if (!spawn.getWorld().isChunkLoaded(spawn.getBlockX() >> 4, spawn.getBlockZ() >> 4)
                    || !Bukkit.isOwnedByCurrentRegion(spawn)
                    || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, spawn)
                    || !ready(actor, slot, before, origin)) {
                return false;
            }
            Snowball projectile = spawn.getWorld().spawn(spawn, Snowball.class, ball -> {
                ItemStack item = before.clone();
                item.setAmount(1);
                ball.setShooter(actor);
                ball.setItem(item);
                ball.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
                this.nativeFirecrackers.shootFromRotation(ball, nativeActor, origin.getPitch(), origin.getYaw());
            });
            if (!projectile.isValid()) {
                return false;
            }
            PlayerLaunchProjectileEvent event = new PlayerLaunchProjectileEvent(actor, before.clone(), projectile);
            boolean accepted = event.callEvent();
            if (!accepted || !projectile.isValid() || !ready(actor, slot, before, origin)) {
                if (Bukkit.isOwnedByCurrentRegion(projectile)) {
                    projectile.remove();
                } else if (this.plugin.isEnabled()) {
                    projectile.getScheduler().run(this.plugin, task -> projectile.remove(), null);
                }
                return false;
            }
            if (event.shouldConsume() && actor.getGameMode() != GameMode.CREATIVE) {
                actor.getInventory().getItem(slot).setAmount(before.getAmount() - 1);
            }
            return true;
        } finally {
            this.launching.remove(actor.getUniqueId());
        }
    }

    private boolean ready(Player actor, EquipmentSlot slot, ItemStack held, Location origin) {
        return this.plugin.isEnabled() && ItemPolicy.special(FirecrackerEffects.ID) && this.plugin.features().enabled("firecracker-throwing")
                && Bukkit.isOwnedByCurrentRegion(actor) && actor.isValid() && !actor.isDead()
                && actor.getGameMode() != GameMode.SPECTATOR && actor.getWorld() == origin.getWorld()
                && actor.getLocation().distanceSquared(origin) < 1e-12
                && actor.getInventory().getItem(slot).equals(held);
    }

    public boolean hit(Object raw, Object result) {
        if (!skipNativeHit(raw)) {
            return false;
        }
        Entity projectile = EntityProxy.INSTANCE.getBukkitEntity(raw);
        if (this.nativeFirecrackers.dispatchSuperHit(raw, result) || !projectile.isValid()) {
            return true;
        }
        try {
            FirecrackerEffects.explode(projectile.getLocation(), projectile);
        } finally {
            projectile.remove();
        }
        return true;
    }
}
