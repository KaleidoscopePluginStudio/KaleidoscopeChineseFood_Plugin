package ict.minesunshineone.chinesefood.event;

import ict.minesunshineone.addons.util.SourceItems;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Source calendar and daily claims; only eligible sessions receive one entity-owned delayed task. */
public final class MidAutumnGift implements Listener,AutoCloseable {
    private static final Map<Integer,LocalDate> DATES=Map.of(2026,LocalDate.of(2026,9,25),2027,LocalDate.of(2027,9,15),2028,LocalDate.of(2028,10,3),2029,LocalDate.of(2029,9,22),2030,LocalDate.of(2030,9,12),2031,LocalDate.of(2031,10,1),2032,LocalDate.of(2032,9,19));
    private static final NamespacedKey CLAIM=new NamespacedKey("kaleidoscope_chinesefood","mid_autumn_claimed"),ADVANCEMENT=new NamespacedKey("kaleidoscope_chinesefood","mid_autumn_festival");
    private final JavaPlugin plugin;private final Clock clock;private volatile boolean closed;
    private final Map<UUID,Pending> pending=new ConcurrentHashMap<>();
    private static final class Pending {final Player player;ScheduledTask task;Pending(Player player){this.player=player;}}
    public MidAutumnGift(JavaPlugin plugin){this(plugin,Clock.systemDefaultZone());}
    MidAutumnGift(JavaPlugin plugin,Clock clock){this.plugin=plugin;this.clock=clock;}
    public static boolean isFestival(LocalDate today){var start=DATES.get(today.getYear());return start!=null&&!today.isBefore(start)&&today.isBefore(start.plusDays(3));}
    @EventHandler public void joined(PlayerJoinEvent event){queue(event.getPlayer());}
    @EventHandler public void respawned(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent event){queue(event.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent event){var attempt=pending.get(event.getPlayer().getUniqueId());if(attempt!=null&&attempt.player==event.getPlayer()&&pending.remove(event.getPlayer().getUniqueId(),attempt)&&attempt.task!=null)attempt.task.cancel();}
    public void start(){for(var player:Bukkit.getOnlinePlayers())queue(player);}
    private void queue(Player player){
        if(closed||!isFestival(LocalDate.now(clock)))return;
        player.getScheduler().run(plugin,task->{
            if(closed||!player.isValid())return;String today=LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);if(today.equals(player.getPersistentDataContainer().get(CLAIM,PersistentDataType.STRING)))return;
            var attempt=new Pending(player);var previous=pending.put(player.getUniqueId(),attempt);if(previous!=null&&previous.task!=null)previous.task.cancel();
            attempt.task=player.getScheduler().runDelayed(plugin,delayed->{if(pending.remove(player.getUniqueId(),attempt)&&!closed)give(player);},()->pending.remove(player.getUniqueId(),attempt),Math.max(1,60-player.getTicksLived()));
            if(attempt.task==null)pending.remove(player.getUniqueId(),attempt);
        },null);
    }
    private boolean give(Player player){
        if(closed||!Bukkit.isOwnedByCurrentRegion(player)||!player.isValid()||player.isDead())return false;
        var date=LocalDate.now(clock);if(!isFestival(date))return false;String today=date.format(DateTimeFormatter.BASIC_ISO_DATE);var data=player.getPersistentDataContainer();String previous=data.get(CLAIM,PersistentDataType.STRING);if(today.equals(previous))return false;
        var item=SourceItems.create("kaleidoscope_chinesefood:mooncake",1);if(item==null)return false;
        data.set(CLAIM,PersistentDataType.STRING,today);boolean delivered=false;
        try{
            var left=player.getInventory().addItem(item);delivered=left.isEmpty();
            if(!delivered)delivered=player.getWorld().dropItem(player.getLocation(),left.values().iterator().next()).isValid();
        }finally{if(!delivered){if(previous==null)data.remove(CLAIM);else data.set(CLAIM,PersistentDataType.STRING,previous);}}
        if(!delivered)return false;
        var advancement=Bukkit.getAdvancement(ADVANCEMENT);if(advancement!=null){var progress=player.getAdvancementProgress(advancement);for(String criterion:progress.getRemainingCriteria())progress.awardCriteria(criterion);}
        player.sendMessage(Component.translatable("message.kaleidoscope_chinesefood.mid_autumn_gift").color(NamedTextColor.GOLD));return true;
    }
    @Override public void close(){closed=true;pending.values().forEach(value->{if(value.task!=null)value.task.cancel();});pending.clear();}
}
