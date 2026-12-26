package ict.minesunshineone.chinesefood.event;

import ict.minesunshineone.chinesefood.plugin.FestivalSettings;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.util.PreparedPlayerOutput;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.persistence.PersistentDataType;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import org.bukkit.inventory.ItemStack;

/** Source calendar and daily claims; only eligible sessions receive one entity-owned delayed task. */
public final class MidAutumnGift implements Listener,AutoCloseable {
    private volatile FestivalSettings.Gift settings = FestivalSettings.DEFAULT.gift();
    private static final NamespacedKey EVE = new NamespacedKey("kaleidoscope_chinesefood", "new_year_eve_claimed");
    private static final Set<LocalDate> EVES = Set.of(LocalDate.of(2027,2,5), LocalDate.of(2028,1,25),
            LocalDate.of(2029,2,12), LocalDate.of(2030,2,2), LocalDate.of(2031,1,22), LocalDate.of(2032,2,10));
    private static final NamespacedKey CLAIM=new NamespacedKey("kaleidoscope_chinesefood","mid_autumn_claimed"),ADVANCEMENT=new NamespacedKey("kaleidoscope_chinesefood","mid_autumn_festival");
    private final AddonPlugin plugin;private final Clock clock;private volatile boolean closed;
    private final Map<UUID,Pending> pending=new ConcurrentHashMap<>();
    private static final class Pending {
        final Player player;
        volatile ScheduledTask task;
        Pending(Player player) { this.player = player; }
        void cancel() {
            ScheduledTask current = task;
            if (current != null) current.cancel();
        }
    }

    public MidAutumnGift(AddonPlugin plugin) { this(plugin, Clock.systemDefaultZone()); }
    MidAutumnGift(AddonPlugin plugin, Clock clock) { this.plugin = plugin; this.clock = clock; }
    public static boolean isFestival(LocalDate today) { return FestivalSettings.DEFAULT.gift().active(today); }
    public void reload(FestivalSettings.Gift next) { this.settings = next; }

    @EventHandler public void joined(PlayerJoinEvent event) { queue(event.getPlayer()); }
    @EventHandler public void respawned(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent event) { queue(event.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Pending attempt = pending.get(id);
        if (attempt != null && attempt.player == event.getPlayer() && pending.remove(id, attempt)) attempt.cancel();
    }

    public void start() {
        if (eligibleToday()) Bukkit.getOnlinePlayers().forEach(this::queue);
    }

    private boolean eligibleToday() {
        var date = LocalDate.now(clock);
        return !closed && plugin.isEnabled() && (plugin.features().enabled("mid-autumn-gift") && settings.active(date)
                || plugin.features().enabled("new-year-eve-gift") && EVES.contains(date));
    }

    private void queue(Player player) {
        if (!eligibleToday()) return;
        SafeScheduler.runEntity(plugin, player, () -> {
            UUID id = player.getUniqueId();
            if (!eligibleToday() || !player.isValid() || Bukkit.getPlayer(id) != player) return;
            var date = LocalDate.now(clock);
            String today = date.format(DateTimeFormatter.BASIC_ISO_DATE);
            var pdc = player.getPersistentDataContainer();
            boolean eveDue = plugin.features().enabled("new-year-eve-gift") && EVES.contains(date)
                    && !today.equals(pdc.get(EVE, PersistentDataType.STRING));
            boolean midAutumnDue = plugin.features().enabled("mid-autumn-gift") && settings.active(date)
                    && !today.equals(pdc.get(CLAIM, PersistentDataType.STRING));
            if (!eveDue && !midAutumnDue) return;
            Pending attempt = new Pending(player);
            Pending previous = pending.put(id, attempt);
            if (previous != null) previous.cancel();
            attempt.task = SafeScheduler.runEntityDelayed(plugin, player, () -> {
                if (pending.remove(id, attempt) && !closed) give(player);
            }, () -> pending.remove(id, attempt), Math.max(1, 60 - player.getTicksLived()));
            if (attempt.task == null || closed || pending.get(id) != attempt) {
                pending.remove(id, attempt);
                attempt.cancel();
            }
        });
    }

    private boolean give(Player player) {
        if (!eligibleToday() || !Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead()) return false;
        var date = LocalDate.now(clock);
        var gift = settings;
        boolean given = false;
        if (EVES.contains(date) && plugin.features().enabled("new-year-eve-gift")) {
            String stamp = date.format(DateTimeFormatter.BASIC_ISO_DATE);
            var pdc = player.getPersistentDataContainer();
            BooleanSupplier allow = () -> eligibleToday() && player.isValid() && !player.isDead()
                    && date.equals(LocalDate.now(clock)) && plugin.features().enabled("new-year-eve-gift")
                    && !stamp.equals(pdc.get(EVE, PersistentDataType.STRING));
            if (allow.getAsBoolean() && PreparedPlayerOutput.claim(player, List.of(NewYearFireworks.gift()), plugin, allow, () -> {
                if (!allow.getAsBoolean()) return false;
                pdc.set(EVE, PersistentDataType.STRING, stamp);
                return true;
            })) {
                player.sendMessage(Component.translatable("message.kaleidoscope_chinesefood.new_year_eve_gift").color(NamedTextColor.GOLD));
                given = true;
            }
        }
        if (!gift.active(date) || !plugin.features().enabled("mid-autumn-gift")) return given;
        String today = date.format(DateTimeFormatter.BASIC_ISO_DATE);
        var data = player.getPersistentDataContainer();
        if (today.equals(data.get(CLAIM, PersistentDataType.STRING))) return given;
        var item = Items.create(gift.item(), 1);
        if (item == null || item.isEmpty() || !gift.item().equals(Items.id(item))) {
            plugin.getLogger().warning("中秋赠礼物品不可用，未记录领取: " + gift.item());
            return given;
        }
        List<ItemStack> rewards = new ArrayList<>();
        int max = Math.max(1, item.getMaxStackSize());
        for (int left = gift.count(); left > 0; left -= max) rewards.add(item.asQuantity(Math.min(left, max)));
        // Overflow drops may be cancelled or trigger a reload. Commit today's existing PDC key
        // only once the entire inventory + drop transaction is still valid.
        BooleanSupplier eligible = () -> !closed && settings == gift && player.isValid()
                && !player.isDead() && plugin.features().enabled("mid-autumn-gift")
                && date.equals(LocalDate.now(clock)) && !today.equals(data.get(CLAIM, PersistentDataType.STRING));
        if (!PreparedPlayerOutput.claim(player, rewards, plugin, eligible, () -> {
            if (!eligible.getAsBoolean()) return false;
            data.set(CLAIM, PersistentDataType.STRING, today);
            return true;
        })) return given;
        var advancement=Bukkit.getAdvancement(ADVANCEMENT);if(advancement!=null){var progress=player.getAdvancementProgress(advancement);for(String criterion:progress.getRemainingCriteria())progress.awardCriteria(criterion);}
        player.sendMessage(Component.translatable("message.kaleidoscope_chinesefood.mid_autumn_gift").color(NamedTextColor.GOLD));return true;
    }
    @Override public void close() {
        closed = true;
        pending.values().forEach(Pending::cancel);
        pending.clear();
    }
}
