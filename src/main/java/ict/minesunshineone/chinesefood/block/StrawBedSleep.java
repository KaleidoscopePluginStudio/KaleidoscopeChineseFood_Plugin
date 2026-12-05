package ict.minesunshineone.chinesefood.block;

import com.destroystokyo.paper.event.player.PlayerSetSpawnEvent;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.Vec3Proxy;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.invoke.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Native sleep checks and events with a narrow bridge for CE's non-vanilla block class. */
public final class StrawBedSleep implements Listener,AutoCloseable {
    private record Session(UUID player,Location head,Direction facing,Location before){}
    private record Pos(UUID world,int x,int y,int z){}
    private record BreakPolicy(UUID player,boolean drops){}
    private final JavaPlugin plugin;
    private final Map<UUID,Session> active=new ConcurrentHashMap<>();
    private final Map<Pos,Session> occupiedBeds=new ConcurrentHashMap<>();
    private final Map<Pos,BreakPolicy> breaks=new ConcurrentHashMap<>();
    private final ThreadLocal<Session> pending=new ThreadLocal<>();
    private volatile boolean closed;
    public StrawBedSleep(JavaPlugin plugin){this.plugin=plugin;}
    public boolean hasSleepers(){return !active.isEmpty();}
    public boolean hasOrientation(){return hasSleepers()||pending.get()!=null;}
    private static Pos key(Location at){return new Pos(at.getWorld().getUID(),at.getBlockX(),at.getBlockY(),at.getBlockZ());}
    private boolean allowed(Player player,Location at){return !closed&&plugin.isEnabled()&&Bukkit.isOwnedByCurrentRegion(player)&&player.isValid()&&!player.isDead()&&player.getGameMode()!=GameMode.SPECTATOR
        &&player.getWorld()==at.getWorld()&&StrawBedStructure.known(at)&&BukkitCraftEngine.instance().antiGriefProvider().test(player,Flag.INTERACT,at);}
    public InteractionResult use(Player player,Object rawPlayer,Location at,ImmutableBlockState state){
        if(pending.get()!=null||player.isSleeping()||!StrawBedStructure.intact(at,state)||!allowed(player,at))return InteractionResult.FAIL;
        var head=StrawBedStructure.head(state)?at:StrawBedStructure.other(at,state);var headState=StrawBedStructure.state(head);var foot=StrawBedStructure.other(head,headState);
        if(!allowed(player,head)||!allowed(player,foot))return InteractionResult.FAIL;
        Object level=BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();Object pos=LocationUtils.toBlockPos(new BlockPos(head.getBlockX(),head.getBlockY(),head.getBlockZ()));Object rule=Native.rule(level,pos);
        if(Native.destroyOnUse(rule)){StrawBedStructure.consume(head);return InteractionResult.SUCCESS_AND_CANCEL;}
        if(headState.get(headState.<Boolean>getProperty("occupied"))){
            boolean live=occupiedBeds.containsKey(key(head));
            if(!live)for(var entity:head.getWorld().getNearbyEntities(new org.bukkit.util.BoundingBox(head.getBlockX()+.01,head.getY(),head.getBlockZ()+.01,head.getBlockX()+.99,head.getY()+1,head.getBlockZ()+.99)))if(entity instanceof Player other&&Bukkit.isOwnedByCurrentRegion(other)&&other.isSleeping()&&other.getBedLocation().getBlock().equals(head.getBlock())){live=true;break;}
            if(live){player.sendActionBar(Component.translatable("block.minecraft.bed.occupied"));return InteractionResult.SUCCESS_AND_CANCEL;}
            occupied(head,false);
        }
        var session=new Session(player.getUniqueId(),head.clone(),StrawBedStructure.facing(headState),player.getLocation());pending.set(session);
        try{
            Object result=Native.sleep(rawPlayer,session.facing,level,pos,rule);
            if(!Native.succeeded(result)){if(forget(session.player)!=null)occupied(head,false);Component message=Native.message(result);if(message!=null)player.sendActionBar(message);}
        }finally{pending.remove();}
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
    private static void occupied(Location at,boolean occupied){
        var state=StrawBedStructure.state(at);if(!StrawBedStructure.intact(at,state))return;var other=StrawBedStructure.other(at,state);var paired=StrawBedStructure.state(other);
        try(var scope=StrawBedStructure.edit(at,other)){
            CraftEngineBlocks.place(at,state.with(state.<Boolean>getProperty("occupied"),occupied),false);CraftEngineBlocks.place(other,paired.with(paired.<Boolean>getProperty("occupied"),occupied),false);
        }catch(RuntimeException error){throw error;}catch(Exception error){throw new IllegalStateException(error);}
    }
    public Boolean start(Object raw,Object pos){
        var session=pending.get();if(session==null||!EntityProxy.INSTANCE.getUUID(raw).equals(session.player))return null;
        var target=LocationUtils.fromBlockPos(pos);if(target.x()!=session.head.getBlockX()||target.y()!=session.head.getBlockY()||target.z()!=session.head.getBlockZ())return false;
        var entity=EntityProxy.INSTANCE.getBukkitEntity(raw);if(!(entity instanceof Player actor)||!allowed(actor,session.head)||actor.getLocation().distanceSquared(session.before)!=0)return false;
        var state=StrawBedStructure.state(session.head);if(!StrawBedStructure.intact(session.head,state)||state.get(state.<Boolean>getProperty("occupied"))||!allowed(actor,StrawBedStructure.other(session.head,state)))return false;
        occupied(session.head,true);Native.begin(raw,pos);active.put(session.player,session);occupiedBeds.put(key(session.head),session);return true;
    }
    public Object orientation(Object raw){var id=EntityProxy.INSTANCE.getUUID(raw);var session=active.get(id);if(session==null){session=pending.get();if(session==null||!session.player.equals(id))return null;}return DirectionUtils.toNMSDirection(session.facing);}
    private Session session(Object raw){var id=EntityProxy.INSTANCE.getUUID(raw);var value=active.get(id);if(value==null){value=pending.get();if(value==null||!value.player.equals(id))return null;}return value;}
    private static boolean present(Session value){var state=StrawBedStructure.state(value.head);return StrawBedStructure.intact(value.head,state)&&StrawBedStructure.head(state)&&StrawBedStructure.facing(state)==value.facing&&state.get(state.<Boolean>getProperty("occupied"));}
    public Boolean valid(Object raw){var value=session(raw);return value==null?null:present(value);}
    public Boolean position(Object raw,Object pos){
        var value=session(raw);if(value==null)return null;var target=LocationUtils.fromBlockPos(pos);
        if(target.x()!=value.head.getBlockX()||target.y()!=value.head.getBlockY()||target.z()!=value.head.getBlockZ()||!present(value))return false;
        Native.position(raw,pos);return true;
    }
    public void tick(Object raw){
        var id=EntityProxy.INSTANCE.getUUID(raw);var session=active.get(id);if(session==null)return;
        if(!(EntityProxy.INSTANCE.getBukkitEntity(raw) instanceof Player actor)||!Bukkit.isOwnedByCurrentRegion(actor))return;
        if(!actor.isSleeping()){forget(id);occupied(session.head,false);return;}
        var state=StrawBedStructure.state(session.head);
        if(!StrawBedStructure.intact(session.head,state)||!state.get(state.<Boolean>getProperty("occupied"))||StrawBedStructure.facing(state)!=session.facing||!Native.canSleep(Native.rule(BukkitAdaptor.adapt(actor.getWorld()).minecraftWorld(),LocationUtils.toBlockPos(new BlockPos(session.head.getBlockX(),session.head.getBlockY(),session.head.getBlockZ()))),BukkitAdaptor.adapt(actor.getWorld()).minecraftWorld()))Native.wake(raw);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void spawn(PlayerSetSpawnEvent event){var session=pending.get();if(session!=null&&session.player.equals(event.getPlayer().getUniqueId()))event.setCancelled(true);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void wake(PlayerBedLeaveEvent event){
        var session=forget(event.getPlayer().getUniqueId());if(session==null)return;
        var state=StrawBedStructure.state(session.head);
        if(StrawBedStructure.intact(session.head,state)&&StrawBedStructure.head(state)&&StrawBedStructure.facing(state)==session.facing&&state.get(state.<Boolean>getProperty("occupied"))){StrawBedStructure.consume(session.head);event.getPlayer().incrementStatistic(Statistic.SLEEP_IN_STRAW_BED);}
    }
    @EventHandler(priority=EventPriority.LOWEST) public void quit(PlayerQuitEvent event){var session=forget(event.getPlayer().getUniqueId());if(session!=null)occupied(session.head,false);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void protect(BlockBreakEvent event){
        var at=event.getBlock().getLocation();var state=StrawBedStructure.state(at);if(!StrawBedStructure.bed(state))return;var other=StrawBedStructure.other(at,state);
        if(!StrawBedStructure.known(other)||StrawBedStructure.pair(state,StrawBedStructure.state(other))&&!BukkitCraftEngine.instance().antiGriefProvider().test(event.getPlayer(),Flag.BREAK,other))event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void breakPolicy(BlockBreakEvent event){
        var at=event.getBlock().getLocation();var state=StrawBedStructure.state(at);if(!StrawBedStructure.bed(state))return;
        var policy=new BreakPolicy(event.getPlayer().getUniqueId(),event.isDropItems()&&event.getPlayer().getGameMode()!=GameMode.CREATIVE);var key=key(at);breaks.put(key,policy);
        event.getPlayer().getScheduler().run(plugin,task->breaks.remove(key,policy),null);
    }
    public void destroyOther(Location at,ImmutableBlockState state,Object raw){
        var actor=EntityProxy.INSTANCE.getBukkitEntity(raw);var policy=breaks.remove(key(at));boolean drops=actor instanceof Player player&&player.getGameMode()!=GameMode.CREATIVE;
        if(policy!=null&&actor.getUniqueId().equals(policy.player))drops=policy.drops;StrawBedStructure.remove(at,state,drops);
    }
    private Session forget(UUID player){var session=active.remove(player);if(session!=null)occupiedBeds.remove(key(session.head),session);return session;}
    @Override public void close(){closed=true;active.clear();occupiedBeds.clear();breaks.clear();pending.remove();}
    private static final class Native {
        private static final Object BED=BlockStateUtils.getBlockOwner(BlockStateUtils.blockDataToBlockState(Bukkit.createBlockData("minecraft:brown_bed")));
        private static final Map<Direction,Object> STATES=new EnumMap<>(Direction.class);
        private static final MethodHandle RULE,SLEEP,DESTROY,CAN_SLEEP,LEFT,RIGHT,POS,SET_BED,WAKE,SYNC,MESSAGE,ADVENTURE;
        private static final Object SLEEPING;
        static{try{
            var lookup=MethodHandles.lookup();Class<?> level=Class.forName("net.minecraft.world.level.Level"),position=Class.forName("net.minecraft.core.BlockPos"),block=Class.forName("net.minecraft.world.level.block.AbstractBedBlock"),state=Class.forName("net.minecraft.world.level.block.state.BlockState"),rule=Class.forName("net.minecraft.world.attribute.BedRule"),player=Class.forName("net.minecraft.server.level.ServerPlayer"),living=Class.forName("net.minecraft.world.entity.LivingEntity"),entity=Class.forName("net.minecraft.world.entity.Entity"),either=Class.forName("com.mojang.datafixers.util.Either");
            RULE=lookup.findVirtual(block,"getBedRule",MethodType.methodType(rule,level,position)).asType(MethodType.methodType(Object.class,Object.class,Object.class,Object.class));
            SLEEP=lookup.findVirtual(player,"startSleepInBed",MethodType.methodType(either,block,state,rule,position,boolean.class)).asType(MethodType.methodType(Object.class,Object.class,Object.class,Object.class,Object.class,Object.class,boolean.class));
            DESTROY=lookup.findVirtual(rule,"destroyOnUse",MethodType.methodType(boolean.class)).asType(MethodType.methodType(boolean.class,Object.class));CAN_SLEEP=lookup.findVirtual(rule,"canSleep",MethodType.methodType(boolean.class,level)).asType(MethodType.methodType(boolean.class,Object.class,Object.class));
            LEFT=lookup.findVirtual(either,"left",MethodType.methodType(Optional.class)).asType(MethodType.methodType(Optional.class,Object.class));RIGHT=lookup.findVirtual(either,"right",MethodType.methodType(Optional.class)).asType(MethodType.methodType(Optional.class,Object.class));
            Class<?> text=Class.forName("net.minecraft.network.chat.Component"),problem=Class.forName("net.minecraft.world.entity.player.Player$BedSleepingProblem");
            MESSAGE=lookup.findVirtual(problem,"message",MethodType.methodType(text)).asType(MethodType.methodType(Object.class,Object.class));ADVENTURE=lookup.findStatic(Class.forName("io.papermc.paper.adventure.PaperAdventure"),"asAdventure",MethodType.methodType(Component.class,text)).asType(MethodType.methodType(Component.class,Object.class));
            POS=MethodHandles.privateLookupIn(living,lookup).findVirtual(living,"setPosToBed",MethodType.methodType(void.class,double.class,position)).asType(MethodType.methodType(void.class,Object.class,double.class,Object.class));SET_BED=lookup.findVirtual(living,"setSleepingPos",MethodType.methodType(void.class,position)).asType(MethodType.methodType(void.class,Object.class,Object.class));
            WAKE=lookup.findVirtual(player,"stopSleepInBed",MethodType.methodType(void.class,boolean.class,boolean.class)).asType(MethodType.methodType(void.class,Object.class,boolean.class,boolean.class));SYNC=lookup.findSetter(entity,"needsSync",boolean.class).asType(MethodType.methodType(void.class,Object.class,boolean.class));SLEEPING=Class.forName("net.minecraft.world.entity.Pose").getField("SLEEPING").get(null);
            for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST))STATES.put(facing,BlockStateUtils.blockDataToBlockState(Bukkit.createBlockData("minecraft:brown_bed[facing="+facing.name().toLowerCase(Locale.ROOT)+",part=head,occupied=false]")));
        }catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}}
        static Object rule(Object level,Object pos){try{return (Object)RULE.invokeExact(BED,level,pos);}catch(Throwable error){throw new IllegalStateException(error);}}
        static boolean destroyOnUse(Object rule){try{return (boolean)DESTROY.invokeExact(rule);}catch(Throwable error){throw new IllegalStateException(error);}}
        static boolean canSleep(Object rule,Object level){try{return (boolean)CAN_SLEEP.invokeExact(rule,level);}catch(Throwable error){throw new IllegalStateException(error);}}
        static Object sleep(Object actor,Direction facing,Object level,Object pos,Object rule){try{return (Object)SLEEP.invokeExact(actor,BED,STATES.get(facing),rule,pos,false);}catch(Throwable error){throw new IllegalStateException("Native straw-bed sleep failed",error);}}
        static boolean succeeded(Object result){try{return ((Optional<?>)RIGHT.invokeExact(result)).isPresent();}catch(Throwable error){throw new IllegalStateException(error);}}
        static Component message(Object result){try{Object problem=((Optional<?>)LEFT.invokeExact(result)).orElse(null);if(problem==null)return null;Object text=(Object)MESSAGE.invokeExact(problem);return text==null?null:(Component)ADVENTURE.invokeExact(text);}catch(Throwable error){throw new IllegalStateException(error);}}
        static void begin(Object raw,Object pos){try{
            var actor=(Player)EntityProxy.INSTANCE.getBukkitEntity(raw);if(actor.isInsideVehicle())actor.leaveVehicle();POS.invokeExact(raw,.25d,pos);EntityProxy.INSTANCE.setPose(raw,SLEEPING);SET_BED.invokeExact(raw,pos);EntityProxy.INSTANCE.setDeltaMovement(raw,Vec3Proxy.INSTANCE.newInstance(0,0,0));SYNC.invokeExact(raw,true);
        }catch(Throwable error){throw new IllegalStateException("Cannot start CE straw-bed pose",error);}}
        static void position(Object raw,Object pos){try{POS.invokeExact(raw,.25d,pos);}catch(Throwable error){throw new IllegalStateException(error);}}
        static void wake(Object raw){try{WAKE.invokeExact(raw,true,true);}catch(Throwable error){throw new IllegalStateException(error);}}
    }
}
