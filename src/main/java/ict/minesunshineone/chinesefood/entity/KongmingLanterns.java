package ict.minesunshineone.chinesefood.entity;

import com.destroystokyo.paper.event.entity.*;
import ict.minesunshineone.addons.util.SourceItems;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class KongmingLanterns implements Listener,AutoCloseable {
    public static final String ID="kaleidoscope_chinesefood:kongming_lantern",MODEL="show:kaleidoscope_chinesefood/kongming_lantern";
    public static final NamespacedKey MARK=new NamespacedKey("kaleidoscope_chinesefood","flying_lantern"),CLOCK=new NamespacedKey("kaleidoscope_chinesefood","lantern_clock"),OWNER=new NamespacedKey("kaleidoscope_chinesefood","lantern_owner");
    private static final Display.Brightness BRIGHT=new Display.Brightness(15,15);
    private final JavaPlugin plugin;private final Map<UUID,Flight> flights=new ConcurrentHashMap<>();private final Set<String> dispensing=ConcurrentHashMap.newKeySet();private volatile boolean closed,ready;private boolean recovered;
    private static final class Flight{final ItemDisplay display;final Object raw;final LanternMotion motion;final UUID owner;int life,age;ScheduledTask task;Flight(ItemDisplay display,int life,int age,UUID owner){this.display=display;this.raw=BukkitAdaptor.adapt(display).minecraftEntity();this.motion=new LanternMotion(display.getUniqueId());this.life=life;this.age=age;this.owner=owner;}}
    public KongmingLanterns(JavaPlugin plugin){this.plugin=plugin;LanternNative.bind();}
    public static long clock(int life,int age){return ((long)age<<32)|(life&0xffffffffL);}
    public static boolean known(Location at){return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at);}
    public boolean marked(Entity entity){return entity instanceof ItemDisplay&&Integer.valueOf(1).equals(entity.getPersistentDataContainer().get(MARK,PersistentDataType.INTEGER));}
    public ItemDisplay spawn(Location at,Vector velocity,UUID owner){
        if(closed||!ready||!plugin.isEnabled()||!known(at))return null;var model=SourceItems.create(MODEL,1);if(model==null||model.isEmpty())return null;
        var result=at.getWorld().spawn(at,ItemDisplay.class,display->{display.getPersistentDataContainer().set(MARK,PersistentDataType.INTEGER,1);display.getPersistentDataContainer().set(CLOCK,PersistentDataType.LONG,clock(400,0));if(owner!=null)display.getPersistentDataContainer().set(OWNER,PersistentDataType.STRING,owner.toString());
            display.setItemStack(model);display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);display.setTransformation(new Transformation(new Vector3f(0,.5f,0),new Quaternionf(),new Vector3f(1),new Quaternionf()));display.setBrightness(BRIGHT);display.setShadowRadius(.3f);display.setDisplayWidth(1);display.setDisplayHeight(1);display.setTeleportDuration(1);display.setViewRange(2.5f);display.setGravity(false);display.setInvulnerable(true);display.setPersistent(true);
            var raw=BukkitAdaptor.adapt(display).minecraftEntity();LanternNative.geometry(raw);LanternNative.velocity(raw,velocity.getX(),velocity.getY(),velocity.getZ());});
        if(!result.isValid())return null;adopt(result);return result;
    }
    private void adopt(ItemDisplay display){if(closed||!ready||!plugin.isEnabled()||!Bukkit.isOwnedByCurrentRegion(display)||flights.containsKey(display.getUniqueId()))return;
        var data=display.getPersistentDataContainer();long saved=data.getOrDefault(CLOCK,PersistentDataType.LONG,clock(400,0));int life=(int)saved,age=(int)(saved>>>32);UUID owner=null;String source=data.get(OWNER,PersistentDataType.STRING);try{if(source!=null)owner=UUID.fromString(source);}catch(IllegalArgumentException bad){display.remove();return;}
        if(life<0||life>400||age<0||age>400){display.remove();return;}var flight=new Flight(display,life,age,owner);if(flights.putIfAbsent(display.getUniqueId(),flight)!=null)return;LanternNative.geometry(flight.raw);
        flight.task=display.getScheduler().runAtFixedRate(plugin,task->{if(closed||!plugin.isEnabled()||!display.isValid()){task.cancel();flights.remove(display.getUniqueId(),flight);return;}tick(flight);},()->flights.remove(display.getUniqueId(),flight),1,1);if(flight.task==null)flights.remove(display.getUniqueId(),flight);
    }
    private void tick(Flight flight){
        if(flight.life<=0){flight.display.remove();return;}flight.age++;LanternNative.move(flight.raw,flight.motion.riseSpeed);flight.display.setRotation(-flight.motion.spin(),0);flight.life--;
        // Only one primitive clock is stored; no full entity/item serialization on the flight path.
        flight.display.getPersistentDataContainer().set(CLOCK,PersistentDataType.LONG,clock(flight.life,flight.age));var at=flight.display.getLocation();
        if(flight.age>1){var above=at.clone().add(0,1,0);if(known(above)&&!above.getBlock().getType().isAir())clear(flight,above);if(!flight.display.isValid())return;if(known(at)&&at.getBlock().getType()==Material.WATER){flight.display.remove();return;}}
        if(flight.life<=0||at.getY()>at.getWorld().getMaxHeight()+20)flight.display.remove();
    }
    private void clear(Flight flight,Location at){
        if(flight.owner!=null){var actor=Bukkit.getPlayer(flight.owner);if(actor==null||!Bukkit.isOwnedByCurrentRegion(actor)||actor.getWorld()!=at.getWorld()||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.BREAK,at))return;}
        var before=at.getBlock().getBlockData();var container=LanternNative.blockEntity(at);var event=new EntityChangeBlockEvent(flight.display,at.getBlock(),Material.AIR.createBlockData());if(!event.callEvent()||!flight.display.isValid()||!Bukkit.isOwnedByCurrentRegion(flight.display)||!known(at)||!at.getBlock().getBlockData().equals(before)||LanternNative.blockEntity(at)!=container)return;LanternNative.remove(at);
    }
    @EventHandler public void added(EntityAddToWorldEvent event){if(marked(event.getEntity()))adopt((ItemDisplay)event.getEntity());}
    @EventHandler(priority=EventPriority.MONITOR) public void reload(CraftEngineReloadEvent event){
        if(closed)return;ready=true;if(recovered)return;recovered=true;
        // Recover already-loaded entities once, using the existing effects service's owning-chunk pattern.
        for(var world:Bukkit.getWorlds())for(var chunk:world.getLoadedChunks()){int x=chunk.getX(),z=chunk.getZ();Bukkit.getRegionScheduler().execute(plugin,world,x,z,()->{if(closed||!world.isChunkLoaded(x,z)||!Bukkit.isOwnedByCurrentRegion(world,x,z))return;for(var entity:world.getChunkAt(x,z).getEntities())if(marked(entity)&&Bukkit.isOwnedByCurrentRegion(entity))adopt((ItemDisplay)entity);});}
    }
    @EventHandler public void removed(EntityRemoveFromWorldEvent event){var flight=flights.remove(event.getEntity().getUniqueId());if(flight!=null&&flight.task!=null)flight.task.cancel();}
    public Object dispense(Object source,Object raw){
        if(closed||!plugin.isEnabled())return null;var stack=ItemStackUtils.asCraftMirror(raw);if(!SourceItems.id(stack).equals(ID))return null;var at=LanternNative.source(source);if(!known(at)||at.getBlock().getType()!=Material.DISPENSER)return null;
        int slot=LanternNative.sourceSlot(source,raw);if(slot<0)return raw;String key=at.getWorld().getUID()+":"+at.getBlockX()+":"+at.getBlockY()+":"+at.getBlockZ();if(!dispensing.add(key))return raw;
        try{var before=stack.clone();var state=at.getBlock().getBlockData();var direction=((Directional)state).getFacing();var target=at.clone().add(direction.getModX(),direction.getModY(),direction.getModZ());if(!known(target)||stack.isEmpty())return LanternNative.sourceItem(source,slot);
            var velocity=new Vector(direction.getModX()*.3,.1,direction.getModZ()*.3);var item=before.clone();item.setAmount(1);var event=new BlockDispenseEvent(at.getBlock(),item,velocity);if(!event.callEvent()||!event.getItem().isSimilar(item)||event.getItem().getAmount()!=1||!known(at)||!stack.equals(before)||!at.getBlock().getBlockData().equals(state)||!LanternNative.sourceOwns(source,raw,slot))return LanternNative.sourceItem(source,slot);
            var motion=event.getVelocity();if(!Double.isFinite(motion.getX())||!Double.isFinite(motion.getY())||!Double.isFinite(motion.getZ()))return LanternNative.sourceItem(source,slot);var lantern=spawn(target.clone().add(.5,.5,.5),motion,null);if(lantern==null)return LanternNative.sourceItem(source,slot);
            if(!known(at)||!stack.equals(before)||!at.getBlock().getBlockData().equals(state)||!LanternNative.sourceOwns(source,raw,slot)){lantern.remove();return LanternNative.sourceItem(source,slot);}LanternNative.consume(raw);LanternNative.launchSound(target);return LanternNative.sourceItem(source,slot);
        }finally{dispensing.remove(key);}
    }
    @Override public void close(){closed=true;for(var flight:flights.values())if(flight.task!=null)flight.task.cancel();flights.clear();dispensing.clear();}
}
