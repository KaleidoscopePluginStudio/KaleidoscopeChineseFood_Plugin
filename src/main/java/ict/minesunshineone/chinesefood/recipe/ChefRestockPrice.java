package ict.minesunshineone.chinesefood.recipe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;

/** 1.21.1 re-sends restocked offers with their existing special prices. */
final class ChefRestockPrice {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private ChefRestockPrice() {}

    static boolean resend(Object npc, Object player) {
        if (!(npc instanceof Villager chef) || !(player instanceof ServerPlayer trader)
                || chef.getTradingPlayer() != trader || !(trader.containerMenu instanceof MerchantMenu menu)
                || !(EntityProxy.INSTANCE.getBukkitEntity(chef) instanceof org.bukkit.entity.Villager bukkitChef)
                || !Bukkit.isOwnedByCurrentRegion(bukkitChef)
                || !Bukkit.isOwnedByCurrentRegion(trader.getBukkitEntity())) return false;
        var profession = bukkitChef.getProfession().getKey().toString();
        if (!profession.equals("kaleidoscope_cookery:chef") && !profession.equals("kaleidoscopecookery:chef")) return false;
        // Advice is inlined into updateSpecialPrices. An open or a level-up also calls it,
        // but must never reuse the previous viewer's price.
        String caller = WALKER.walk(frames -> frames
                .dropWhile(f -> f.getDeclaringClass() != Villager.class || !f.getMethodName().equals("updateSpecialPrices"))
                .skip(1).findFirst().filter(f -> f.getDeclaringClass() == Villager.class)
                .map(StackWalker.StackFrame::getMethodName).orElse(""));
        if (!caller.equals("restock") && !caller.equals("catchUpDemand")
                && !caller.equals("onReputationEventFrom") && !caller.equals("gossip")) return false;
        var offers = chef.getOffers();
        if (offers.isEmpty() || menu.getOffers() != offers) return false;
        // 1.21.1 saves gossip changes, but neither re-prices nor re-sends an open menu for them.
        if (caller.equals("onReputationEventFrom") || caller.equals("gossip")) return true;
        // Keep 26.3's result-slot reconciliation and CE's outbound item projection. Demand,
        // use limits, Bukkit replenishment events, counters and normal quote initialization stay native.
        menu.updateSellItem();
        trader.sendMerchantOffers(menu.containerId, offers, chef.getVillagerData().level(),
                chef.getVillagerXp(), chef.showProgressBar(), chef.canRestock());
        return true;
    }
}
