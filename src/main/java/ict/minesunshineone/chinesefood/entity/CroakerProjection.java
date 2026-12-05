package ict.minesunshineone.chinesefood.entity;

import ict.minesunshineone.addons.block.entity.render.ItemDisplaySlots;
import io.papermc.paper.event.player.*;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Vector3f;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;

/** Native cod owns gameplay. shortcut: client-only overlays/names need verified client-render support for exact parity; two packet meshes cover the tracked body/tail. */
public final class CroakerProjection implements Listener,AutoCloseable {
    private final JavaPlugin plugin;
    private final Map<UUID,State> states=new ConcurrentHashMap<>();
    private final Map<Integer,State> ids=new ConcurrentHashMap<>();
    private volatile Item[] models;
    private volatile boolean closed;
    private final CroakerHooks hooks;
    public final Consumer<Object> tickCallback=this::tick;
    public final BiPredicate<Object,Object> metadataCallback=this::metadata;
    private final class State {
        final Cod fish;final Object raw;final int id;final ItemDisplaySlots display;final Map<UUID,Player> observers=new ConcurrentHashMap<>();BlockPos anchor;volatile byte flags;volatile boolean removed,ready;int lastFrame=Integer.MIN_VALUE;
        State(Cod fish){this.fish=fish;raw=net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy.INSTANCE.getEntity(fish);id=fish.getEntityId();var at=fish.getLocation();anchor=new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ());display=new ItemDisplaySlots(plugin,anchor,2,2f);boolean ready=false;try{snapshot(true);ready=true;}finally{if(!ready)display.deactivate();}}
        void snapshot(boolean force){
            Item[] current=models;if(current==null||removed)return;byte previous=flags;flags=CroakerNative.flags(raw);if((flags&0x20)!=0){display.publish(Arrays.asList(null,null));ready=false;return;}if((previous&0x20)!=0)force=true;int age=fish.getTicksLived();if(!force&&(age==lastFrame||(age&1)!=0))return;
            var at=fish.getLocation();if(Math.abs(at.getX()-anchor.x())>32||Math.abs(at.getY()-anchor.y())>32||Math.abs(at.getZ()-anchor.z())>32){anchor=new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ());display.relocate(anchor);}
            var light=fish.getEyeLocation().getBlock();int brightness=(light.getLightFromSky()<<20)|(((flags&1)!=0?15:light.getLightFromBlocks())<<4);
            var pose=CroakerPose.at(CroakerNative.yaw(raw),age,fish.isInWater(),CroakerNative.death(raw));var position=new Vector3f((float)(at.getX()-anchor.x()-.5),(float)(at.getY()-anchor.y()-.5),(float)(at.getZ()-anchor.z()-.5));
            display.publish(List.of(new ItemDisplaySlots.Draw(new ItemDisplaySlots.Appearance(current[0],new Vector3f(1),pose.body(),(byte)0,brightness),new Vector3f(position).add(pose.bodyOffset())),new ItemDisplaySlots.Draw(new ItemDisplaySlots.Appearance(current[1],new Vector3f(1),pose.tail(),(byte)0,brightness),new Vector3f(position).add(pose.tailOffset()))));lastFrame=age;ready=true;
        }
    }
    public CroakerProjection(JavaPlugin plugin){this.plugin=plugin;CroakerNative.warmup();reloadModels();hooks=new CroakerHooks(plugin.getName());plugin.getServer().getPluginManager().registerEvents(this,plugin);}
    public boolean hasStates(){return !closed&&!ids.isEmpty();}
    public boolean available(){return !closed&&models!=null;}
    private void reloadModels(){
        Item body=Item.byId(Key.of("show:kaleidoscope_chinesefood/yellow_croaker/body")),tail=Item.byId(Key.of("show:kaleidoscope_chinesefood/yellow_croaker/tail"));
        models=body==null||body.isEmpty()||tail==null||tail.isEmpty()?null:new Item[]{body,tail};
        if(models==null)for(var state:new ArrayList<>(states.values()))detach(state,true);
    }
    @EventHandler public void reload(net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent event){reloadModels();}
    private State adopt(Cod fish){
        if(!available()||!Bukkit.isOwnedByCurrentRegion(fish)||CroakerNative.removed(net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy.INSTANCE.getEntity(fish))||!YellowCroakers.isYellow(fish))return null;
        State old=states.get(fish.getUniqueId());if(old!=null&&old.fish==fish&&!old.removed)return old;
        if(old!=null)detach(old,false);var state=new State(fish);states.put(fish.getUniqueId(),state);ids.put(state.id,state);
        for(Player viewer:fish.getTrackedBy()){state.observers.put(viewer.getUniqueId(),viewer);show(state,viewer,true);}
        return state;
    }
    private void tick(Object raw){
        if(!available())return;
        try{
            var entity=EntityProxy.INSTANCE.getBukkitEntity(raw);if(!(entity instanceof Cod fish)||!Bukkit.isOwnedByCurrentRegion(fish)||CroakerNative.removed(raw))return;
            State state=states.get(fish.getUniqueId());if(!YellowCroakers.isYellow(fish)){if(state!=null)detach(state,true);return;}
            if(state==null){if(fish.getTrackedBy().isEmpty())return;state=adopt(fish);}
            if(state!=null&&state.raw==raw&&!state.removed)state.snapshot(false);
        }catch(RuntimeException error){models=null;for(State state:new ArrayList<>(states.values()))detach(state,true);plugin.getLogger().log(java.util.logging.Level.SEVERE,"Cannot project yellow croaker; native cod restored until resource reload",error);}
    }
    private boolean metadata(Object packet,Object buffer){int id=CroakerNative.packetId(packet);State state=ids.get(id);if(state==null||state.removed||!state.ready||!available())return false;var original=CroakerNative.values(packet);var values=CroakerNative.hidden(original,state.flags);if(values==original)return false;CroakerNative.write(buffer,id,values);return true;}
    private void show(State state,Player viewer,boolean retry){
        if(!available()||state.removed||state.observers.get(viewer.getUniqueId())!=viewer)return;var player=BukkitAdaptor.adapt(viewer);
        if(player!=null){if(player.platformPlayer()!=viewer){if(removeObserver(state,viewer)&&state.observers.isEmpty())detach(state,false);return;}state.display.show(player);player.sendPacket(CroakerNative.flagsPacket(state.id,state.flags),false);}
        else if(retry)viewer.getScheduler().runDelayed(plugin,task->show(state,viewer,false),null,1);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void track(PlayerTrackEntityEvent event){
        if(!(event.getEntity() instanceof Cod fish)||!available())return;Player online=Bukkit.getPlayer(event.getPlayer().getUniqueId());if(online!=null&&online!=event.getPlayer())return;State state=states.get(fish.getUniqueId());if(state==null&&Bukkit.isOwnedByCurrentRegion(fish))state=adopt(fish);if(state!=null){state.observers.put(event.getPlayer().getUniqueId(),event.getPlayer());show(state,event.getPlayer(),true);}
    }
    private boolean removeObserver(State state,Player viewer){boolean[] removed={false};state.observers.computeIfPresent(viewer.getUniqueId(),(id,current)->{if(current!=viewer)return current;removed[0]=true;return null;});return removed[0];}
    @EventHandler public void untrack(PlayerUntrackEntityEvent event){State state=states.get(event.getEntity().getUniqueId());if(state!=null&&removeObserver(state,event.getPlayer())){var player=BukkitAdaptor.adapt(event.getPlayer());if(player!=null&&player.platformPlayer()==event.getPlayer())state.display.hide(player);if(state.observers.isEmpty())detach(state,false);}}
    @EventHandler public void removed(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent event){State state=states.get(event.getEntity().getUniqueId());if(state!=null&&state.fish==event.getEntity())detach(state,false);}
    @EventHandler public void quit(PlayerQuitEvent event){for(State state:states.values())if(removeObserver(state,event.getPlayer())&&state.observers.isEmpty())detach(state,false);}
    private void detach(State state,boolean restore){
        if(!states.remove(state.fish.getUniqueId(),state))return;ids.remove(state.id,state);state.removed=true;state.display.deactivate();
        if(restore){Object packet=CroakerNative.flagsPacket(state.id,state.flags);for(Player viewer:state.observers.values()){var player=BukkitAdaptor.adapt(viewer);if(player!=null)player.sendPacket(packet,false);}}
        state.observers.clear();
    }
    @Override public void close(){if(closed)return;closed=true;HandlerList.unregisterAll(this);try{hooks.close();}finally{for(State state:new ArrayList<>(states.values()))detach(state,true);}}
}
