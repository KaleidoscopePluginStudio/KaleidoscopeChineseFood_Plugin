package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.FuBehavior;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.world.*;
import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Only unresolved one-block dependencies are indexed; no wall or world scanning. */
public final class FuUpdates implements Listener,AutoCloseable {
    private record Chunk(UUID world,int x,int z){}
    private record Point(UUID world,int x,int y,int z){
        Location location(){var level=Bukkit.getWorld(world);return level==null?null:new Location(level,x,y,z);}
        Chunk chunk(){return new Chunk(world,x>>4,z>>4);}
    }
    private final JavaPlugin plugin;private final Map<Chunk,Set<Point>> waiting=new ConcurrentHashMap<>();
    private final Map<Point,ScheduledTask> scheduled=new ConcurrentHashMap<>();private volatile boolean closed;
    public FuUpdates(JavaPlugin plugin){this.plugin=plugin;}
    private static Point point(Location at){return new Point(at.getWorld().getUID(),at.getBlockX(),at.getBlockY(),at.getBlockZ());}
    public static boolean known(Location at){return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at);}
    public synchronized void defer(Location fu,Location backing){
        if(closed)return;var origin=point(fu);var dependency=point(backing).chunk();
        waiting.computeIfAbsent(dependency,key->ConcurrentHashMap.newKeySet()).add(origin);
        if(backing.getWorld().isChunkLoaded(dependency.x,dependency.z))queue(origin,20);
    }
    private synchronized void queue(Point origin,long delay){
        var at=origin.location();if(closed||at==null||!at.getWorld().isChunkLoaded(origin.x>>4,origin.z>>4))return;
        scheduled.computeIfAbsent(origin,key->Bukkit.getRegionScheduler().runDelayed(plugin,at,task->{
            scheduled.remove(key);if(closed||!known(at))return;
            var state=CraftEngineBlocks.getCustomBlockState(at.getBlock());var behavior=FuBehavior.from(state);
            if(behavior!=null)behavior.refresh(at,state);else if(state!=null&&state.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.BannerBehavior.class) instanceof ict.minesunshineone.chinesefood.block.behavior.BannerBehavior banner)banner.refresh(at,state);else if(state!=null&&state.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.CoupletBehavior.class) instanceof ict.minesunshineone.chinesefood.block.behavior.CoupletBehavior couplet)couplet.refresh(at,state);else forget(at);
        },delay));
    }
    public synchronized void forget(Location at){
        var key=point(at);var task=scheduled.remove(key);if(task!=null)task.cancel();
        waiting.forEach((chunk,points)->waiting.computeIfPresent(chunk,(ignored,current)->{current.remove(key);return current.isEmpty()?null:current;}));
    }
    @EventHandler public void load(ChunkLoadEvent event){
        if(waiting.isEmpty())return;
        var key=new Chunk(event.getWorld().getUID(),event.getChunk().getX(),event.getChunk().getZ());
        synchronized(this){
            var points=waiting.get(key);
            if(points!=null)for(var point:List.copyOf(points))queue(point,1);
        }
    }
    @EventHandler public void unload(ChunkUnloadEvent event){
        if(scheduled.isEmpty()&&waiting.isEmpty())return;
        var chunk=new Chunk(event.getWorld().getUID(),event.getChunk().getX(),event.getChunk().getZ());
        synchronized(this){
            if(scheduled.isEmpty()&&waiting.isEmpty())return;
            scheduled.forEach((point,task)->{if(point.chunk().equals(chunk)&&scheduled.remove(point,task))task.cancel();});
            waiting.forEach((key,points)->waiting.computeIfPresent(key,(ignored,current)->{current.removeIf(point->point.chunk().equals(chunk));return current.isEmpty()?null:current;}));
        }
    }
    @EventHandler public void unload(WorldUnloadEvent event){
        if(scheduled.isEmpty()&&waiting.isEmpty())return;
        var world=event.getWorld().getUID();
        synchronized(this){
            if(scheduled.isEmpty()&&waiting.isEmpty())return;
            scheduled.forEach((point,task)->{if(point.world.equals(world)&&scheduled.remove(point,task))task.cancel();});
            waiting.keySet().removeIf(key->key.world.equals(world));
        }
    }
    @Override public synchronized void close(){closed=true;scheduled.values().forEach(ScheduledTask::cancel);scheduled.clear();waiting.clear();}
}
