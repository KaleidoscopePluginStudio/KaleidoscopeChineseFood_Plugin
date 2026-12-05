package ict.minesunshineone.chinesefood.recipe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.event.entity.EntityPotionEffectEvent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** The source Chef levels up after forty non-trading AI ticks, not inside the purchase. */
final class ChefCareer {
    private static final int DELAY = 40;
    private record Pending(int rank, int ticks) {}
    // The original timer is transient. Weak keys do not keep unloaded villagers alive.
    private final Map<Villager, Pending> pending = Collections.synchronizedMap(new WeakHashMap<>());

    boolean hasPending() { return !pending.isEmpty(); }

    boolean defer(Object npc) {
        if (!(npc instanceof Villager chef) || !isOwnedChef(chef)) return false;
        pending.put(chef, new Pending(chef.getVillagerData().level(), DELAY));
        return true;
    }

    void tick(Object npc, Object level) {
        if (!(npc instanceof Villager chef) || !(level instanceof ServerLevel world)) return;
        var wait = pending.get(chef);
        if (wait == null) return;
        int rank = chef.getVillagerData().level();
        if (chef.level() != world || !chef.isAlive() || !isOwnedChef(chef) || rank != wait.rank()
                || !VillagerData.canLevelUp(rank) || chef.getVillagerXp() < VillagerData.getMaxXpPerLevel(rank)) {
            pending.remove(chef);
            return;
        }
        if (chef.isTrading() || chef.isNoAi()) return;
        if (wait.ticks() > 1) {
            pending.put(chef, new Pending(rank, wait.ticks() - 1));
            return;
        }
        pending.remove(chef);
        chef.increaseMerchantCareer(world);
        chef.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0), EntityPotionEffectEvent.Cause.VILLAGER_TRADE);
    }

    void clear() { pending.clear(); }

    private static boolean isOwnedChef(Villager chef) {
        if (!(EntityProxy.INSTANCE.getBukkitEntity(chef) instanceof org.bukkit.entity.Villager bukkitChef)
                || !Bukkit.isOwnedByCurrentRegion(bukkitChef)) return false;
        var key = bukkitChef.getProfession().getKey().toString();
        return key.equals("kaleidoscope_cookery:chef") || key.equals("kaleidoscopecookery:chef");
    }
}
