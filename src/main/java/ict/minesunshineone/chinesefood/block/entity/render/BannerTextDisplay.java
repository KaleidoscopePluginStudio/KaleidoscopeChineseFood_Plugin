package ict.minesunshineone.chinesefood.block.entity.render;

import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.entity.data.DisplayData;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.entity.player.Player;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.*;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityTypesProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.Vec3Proxy;
import it.unimi.dsi.fastutil.ints.IntList;
import org.bukkit.plugin.Plugin;
import org.joml.Vector3f;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.lang.invoke.*;

/** One tracked frame per owner; at most thirteen virtual labels, with no server entities or ticker. */
public final class BannerTextDisplay implements BlockEntityElement {
    private static final MethodHandle TO_NATIVE=converter();
    private static MethodHandle converter(){try{return MethodHandles.publicLookup().findStatic(Class.forName("io.papermc.paper.adventure.PaperAdventure"),"asVanilla",MethodType.methodType(Class.forName("net.minecraft.network.chat.Component"),Component.class)).asType(MethodType.methodType(Object.class,Component.class));}catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}}
    private static Object text(Component text){try{return (Object)TO_NATIVE.invokeExact(text);}catch(Throwable error){throw new IllegalStateException("Cannot encode banner text",error);}}
    public record Label(Component text,float x,float y,float z,float yaw,boolean glow){}
    private record Frame(List<Object> packets){}
    private record Viewer(Player player,Frame sent){}
    private static final Map<UUID,Set<BannerTextDisplay>> BY_PLAYER=new ConcurrentHashMap<>();
    private static final Map<Plugin,Set<BannerTextDisplay>> BY_OWNER=new ConcurrentHashMap<>();
    private final Plugin plugin;private final BlockPos pos;private final List<Integer> ids=new ArrayList<>();private final List<UUID> uuids=new ArrayList<>();
    private volatile Object remove;private List<Label> labels=List.of();
    private final Map<UUID,Viewer> viewers=new ConcurrentHashMap<>();private volatile Frame frame;private volatile boolean active;
    public BannerTextDisplay(Plugin plugin,BlockPos pos){this.plugin=plugin;this.pos=pos;}
    public void publish(Component text,Vector3f offset,float yaw,boolean glow){
        publish(text==null?List.of():List.of(new Label(text,offset.x,offset.y,offset.z,yaw,glow)));
    }
    public void publish(List<Label> nextLabels){
        if(nextLabels.size()>13)throw new IllegalArgumentException("Wall text label limit");if(labels.equals(nextLabels))return;labels=List.copyOf(nextLabels);
        if(labels.isEmpty()){if(frame==null)return;frame=null;reconcile();return;}
        if(ids.size()<labels.size()){while(ids.size()<labels.size()){ids.add(EntityUtils.ENTITY_COUNTER.incrementAndGet());uuids.add(UUID.randomUUID());}remove=ClientboundRemoveEntitiesPacketProxy.INSTANCE.newInstance(IntList.of(ids.stream().mapToInt(Integer::intValue).toArray()));}
        var packets=new ArrayList<Object>(labels.size()*2);for(int index=0;index<labels.size();index++){var label=labels.get(index);
        List<Object> values=new ArrayList<>();DisplayData.TextDisplayData.Text.addEntityData(text(label.text),values);
        DisplayData.TextDisplayData.Scale.addEntityData(new Vector3f(.72f),values);DisplayData.TextDisplayData.BackgroundColor.addEntityData(0,values);
        DisplayData.TextDisplayData.LineWidth.addEntityData(4096,values);DisplayData.TextDisplayData.Flags.addEntityData((byte)0,values);DisplayData.TextDisplayData.TextOpacity.addEntityData((byte)-1,values);
        DisplayData.TextDisplayData.BrightnessOverride.addEntityData(label.glow?15728880:-1,values);DisplayData.TextDisplayData.SharedFlags.addEntityData(label.glow?(byte)0x40:(byte)0,values);DisplayData.TextDisplayData.GlowColorOverride.addEntityData(0,values);
        packets.add(ClientboundAddEntityPacketProxy.INSTANCE.newInstance(ids.get(index),uuids.get(index),pos.x()+.5+label.x,pos.y()+.5+label.y,pos.z()+.5+label.z,0,label.yaw,EntityTypesProxy.TEXT_DISPLAY,0,Vec3Proxy.ZERO,0));packets.add(ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(ids.get(index),values));}
        var next=new Frame(List.copyOf(packets));
        frame=next;reconcile();
    }
    private void remove(Player player){var packet=remove;if(packet!=null)player.sendPacket(packet,false);}
    private void send(Player player,Frame value){if(active&&plugin.isEnabled()){remove(player);player.sendPackets(value.packets,false);}}
    private Viewer current(Viewer viewer){var value=frame;if(viewer.sent==value)return viewer;if(value!=null)send(viewer.player,value);else remove(viewer.player);return new Viewer(viewer.player,value);}
    private void reconcile(){viewers.forEach((key,ignored)->viewers.computeIfPresent(key,(id,viewer)->current(viewer)));}
    @Override public synchronized void show(Player player){if(!active||!plugin.isEnabled())return;viewers.compute(player.uuid(),(key,previous)->{var value=frame;BY_PLAYER.computeIfAbsent(key,id->ConcurrentHashMap.newKeySet()).add(this);if(value!=null)send(player,value);return new Viewer(player,value);});}
    @Override public void update(Player player){viewers.computeIfPresent(player.uuid(),(key,viewer)->viewer.player!=player?viewer:current(viewer));}
    private void forget(UUID id){BY_PLAYER.computeIfPresent(id,(key,values)->{values.remove(this);return values.isEmpty()?null:values;});}
    @Override public void hide(Player player){viewers.computeIfPresent(player.uuid(),(key,viewer)->{if(viewer.player!=player)return viewer;remove(player);forget(key);return null;});}
    @Override public void activate(){active=plugin.isEnabled();if(active)BY_OWNER.computeIfAbsent(plugin,key->ConcurrentHashMap.newKeySet()).add(this);}
    @Override public synchronized void deactivate(){active=false;viewers.forEach((key,viewer)->{remove(viewer.player);forget(key);});viewers.clear();BY_OWNER.computeIfPresent(plugin,(key,values)->{values.remove(this);return values.isEmpty()?null:values;});}
    public static void quit(org.bukkit.entity.Player actor){var values=BY_PLAYER.get(actor.getUniqueId());if(values!=null)for(var display:new ArrayList<>(values))display.viewers.computeIfPresent(actor.getUniqueId(),(key,viewer)->{if(viewer.player.platformPlayer()!=actor)return viewer;display.forget(key);return null;});}
    public static void close(Plugin plugin){var values=BY_OWNER.remove(plugin);if(values!=null)new ArrayList<>(values).forEach(BannerTextDisplay::deactivate);}
}
