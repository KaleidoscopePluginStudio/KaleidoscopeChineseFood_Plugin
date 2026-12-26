package ict.minesunshineone.chinesefood.compat;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.EntityPotionEffectEvent;

/** The source Chef levels up after forty non-trading AI ticks, not inside the purchase. */
final class ChefCareerCompat {
    private static final int DELAY = 40;
    private static final long STALE_MILLIS = 300_000L;

    private record Pending(int rank, int ticks, long createdAt) { }

    private final ConcurrentHashMap<UUID, Pending> pending = new ConcurrentHashMap<>();

    boolean hasPending() {
        return !this.pending.isEmpty();
    }

    boolean defer(Object npc) {
        if (!VillagerDataCompat.isVillager(npc) || !(npc instanceof LivingEntity living) || !isOwnedChef(npc)) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (this.pending.size() > 64) {
            this.pending.entrySet().removeIf(entry -> now - entry.getValue().createdAt() > STALE_MILLIS);
        }
        int rank = VillagerDataCompat.level(VillagerDataCompat.getVillagerData(npc));
        this.pending.put(living.getUUID(), new Pending(rank, DELAY, now));
        return true;
    }

    void tick(Object npc, Object rawLevel) {
        if (!VillagerDataCompat.isVillager(npc) || !(npc instanceof LivingEntity living)) {
            return;
        }
        UUID id = living.getUUID();
        Pending wait = this.pending.get(id);
        if (wait == null) {
            return;
        }
        ServerLevel world = rawLevel instanceof ServerLevel sl
                ? sl
                : (living.level() instanceof ServerLevel sl2 ? sl2 : null);
        if (world == null) {
            return;
        }
        int rank = VillagerDataCompat.level(VillagerDataCompat.getVillagerData(npc));
        if (living.level() != world || !living.isAlive() || !isOwnedChef(npc) || rank != wait.rank()
                || !VillagerDataCompat.canLevelUp(rank)
                || VillagerDataCompat.villagerXp(npc) < VillagerDataCompat.maxXpPerLevel(rank)) {
            this.pending.remove(id, wait);
            return;
        }
        if (VillagerDataCompat.isTrading(npc) || (npc instanceof Mob mob && mob.isNoAi())) {
            return;
        }
        if (wait.ticks() > 1) {
            this.pending.put(id, new Pending(rank, wait.ticks() - 1, wait.createdAt()));
            return;
        }
        this.pending.remove(id, wait);
        VillagerDataCompat.increaseMerchantCareer(npc, world);
        living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0), EntityPotionEffectEvent.Cause.VILLAGER_TRADE);
    }

    void clear() {
        this.pending.clear();
    }

    private static boolean isOwnedChef(Object chef) {
        if (!(EntityProxy.INSTANCE.getBukkitEntity(chef) instanceof Villager bukkitChef)
                || !Bukkit.isOwnedByCurrentRegion(bukkitChef)) {
            return false;
        }
        String key = bukkitChef.getProfession().getKey().toString();
        return key.equals("kaleidoscope_cookery:chef") || key.equals("kaleidoscopecookery:chef");
    }
}
