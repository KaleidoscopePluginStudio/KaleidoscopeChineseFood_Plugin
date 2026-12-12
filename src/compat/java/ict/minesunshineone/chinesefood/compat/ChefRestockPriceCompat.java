package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Villager;

/** 1.21.1 re-sends restocked offers with their existing special prices. */
final class ChefRestockPriceCompat {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final MethodHandle MENU_UPDATE_SELL_ITEM;
    private static final MethodHandle MENU_TRADE_CONTAINER;

    static {
        MethodHandle menuUpdate = null;
        MethodHandle containerGetter = null;
        try {
            Method method = MerchantMenu.class.getMethod("updateSellItem");
            menuUpdate = MethodHandles.publicLookup().unreflect(method)
                    .asType(MethodType.methodType(void.class, MerchantMenu.class));
        } catch (ReflectiveOperationException absentBefore26_3) {
            try {
                Field field = MerchantMenu.class.getDeclaredField("tradeContainer");
                field.setAccessible(true);
                containerGetter = MethodHandles.lookup().unreflectGetter(field)
                        .asType(MethodType.methodType(MerchantContainer.class, MerchantMenu.class));
            } catch (ReflectiveOperationException error) {
                throw new ExceptionInInitializerError(error);
            }
        }
        MENU_UPDATE_SELL_ITEM = menuUpdate;
        MENU_TRADE_CONTAINER = containerGetter;
    }

    private ChefRestockPriceCompat() { }

    static boolean resend(Object npc, Object player) {
        Class<?> villagerClass = VillagerDataCompat.villagerClass();
        if (!villagerClass.isInstance(npc) || !(player instanceof ServerPlayer trader)
                || VillagerDataCompat.tradingPlayer(npc) != trader
                || !(trader.containerMenu instanceof MerchantMenu menu)
                || !(EntityProxy.INSTANCE.getBukkitEntity(npc) instanceof Villager bukkitChef)
                || !Bukkit.isOwnedByCurrentRegion(bukkitChef)
                || !Bukkit.isOwnedByCurrentRegion(trader.getBukkitEntity())) {
            return false;
        }
        String profession = bukkitChef.getProfession().getKey().toString();
        if (!profession.equals("kaleidoscope_cookery:chef") && !profession.equals("kaleidoscopecookery:chef")) {
            return false;
        }
        String caller = WALKER.walk(frames -> frames
                .dropWhile(f -> f.getDeclaringClass() != villagerClass || !f.getMethodName().equals("updateSpecialPrices"))
                .skip(1)
                .findFirst()
                .filter(f -> f.getDeclaringClass() == villagerClass)
                .map(StackWalker.StackFrame::getMethodName)
                .orElse(""));
        if (!caller.equals("restock") && !caller.equals("catchUpDemand")
                && !caller.equals("onReputationEventFrom") && !caller.equals("gossip")) {
            return false;
        }
        MerchantOffers offers = (MerchantOffers) VillagerDataCompat.offers(npc);
        if (offers.isEmpty() || menu.getOffers() != offers) {
            return false;
        }
        if (caller.equals("onReputationEventFrom") || caller.equals("gossip")) {
            return true;
        }
        updateSellItem(menu);
        trader.sendMerchantOffers(
                menu.containerId,
                offers,
                VillagerDataCompat.level(VillagerDataCompat.getVillagerData(npc)),
                VillagerDataCompat.villagerXp(npc),
                VillagerDataCompat.showProgressBar(npc),
                VillagerDataCompat.canRestock(npc));
        return true;
    }

    private static void updateSellItem(MerchantMenu menu) {
        try {
            if (MENU_UPDATE_SELL_ITEM != null) {
                MENU_UPDATE_SELL_ITEM.invokeExact(menu);
            } else {
                ((MerchantContainer) MENU_TRADE_CONTAINER.invokeExact(menu)).updateSellItem();
            }
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot update merchant sell item", error);
        }
    }
}
