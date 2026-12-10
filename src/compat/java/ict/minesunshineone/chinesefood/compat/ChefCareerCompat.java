package ict.minesunshineone.chinesefood.compat;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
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

    private record Pending(int rank, int ticks) { }

    private final Map<Object, Pending> pending = Collections.synchronizedMap(new WeakHashMap<>());

    boolean hasPending() {
        return !this.pending.isEmpty();
    }

    boolean defer(Object npc) {
        if (!VillagerDataCompat.isVillager(npc) || !isOwnedChef(npc)) {
            return false;
        }
        int rank = VillagerDataCompat.level(VillagerDataCompat.getVillagerData(npc));
        this.pending.put(npc, new Pending(rank, DELAY));
        return true;
    }

    void tick(Object npc, Object rawLevel) {
        if (!VillagerDataCompat.isVillager(npc) || !(npc instanceof LivingEntity living)) {
            return;
        }
        ServerLevel world = rawLevel instanceof ServerLevel sl
                ? sl
                : (living.level() instanceof ServerLevel sl2 ? sl2 : null);
        if (world == null) {
            return;
        }
        Pending wait = this.pending.get(npc);
        if (wait == null) {
            return;
        }
        int rank = VillagerDataCompat.level(VillagerDataCompat.getVillagerData(npc));
        if (living.level() != world || !living.isAlive() || !isOwnedChef(npc) || rank != wait.rank()
                || !VillagerDataCompat.canLevelUp(rank)
                || VillagerDataCompat.villagerXp(npc) < VillagerDataCompat.maxXpPerLevel(rank)) {
            this.pending.remove(npc);
            return;
        }
        if (VillagerDataCompat.isTrading(npc) || (npc instanceof Mob mob && mob.isNoAi())) {
            return;
        }
        if (wait.ticks() > 1) {
            this.pending.put(npc, new Pending(rank, wait.ticks() - 1));
            return;
        }
        this.pending.remove(npc);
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
