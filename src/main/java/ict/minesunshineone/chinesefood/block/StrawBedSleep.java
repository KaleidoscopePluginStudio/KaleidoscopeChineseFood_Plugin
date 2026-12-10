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
        Object level=BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();Object pos=LocationUtils.toBlockPos(new BlockPos(head.getBlockX(),head.getBlockY(),head.getBlockZ()));var rule=Native.rule(level,pos);
        if(Native.destroyOnUse(rule)){StrawBedStructure.consume(head);return InteractionResult.SUCCESS_AND_CANCEL;}
        if(headState.get(headState.<Boolean>getProperty("occupied"))){
            boolean live=occupiedBeds.containsKey(key(head));
            if(!live)for(var entity:head.getWorld().getNearbyEntities(new org.bukkit.util.BoundingBox(head.getBlockX()+.01,head.getY(),head.getBlockZ()+.01,head.getBlockX()+.99,head.getY()+1,head.getBlockZ()+.99)))if(entity instanceof Player other&&Bukkit.isOwnedByCurrentRegion(other)&&other.isSleeping()&&other.getBedLocation().getBlock().equals(head.getBlock())){live=true;break;}
            if(live){player.sendActionBar(Component.translatable("block.minecraft.bed.occupied"));return InteractionResult.SUCCESS_AND_CANCEL;}
            occupied(head,false);
        }
        var session=new Session(player.getUniqueId(),head.clone(),StrawBedStructure.facing(headState),player.getLocation());pending.set(session);
        try{
            var result=Native.sleep(rawPlayer,session.facing,level,pos,rule);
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
        private static final net.minecraft.world.level.block.AbstractBedBlock BED =
                (net.minecraft.world.level.block.AbstractBedBlock) BlockStateUtils.getBlockOwner(
                        BlockStateUtils.blockDataToBlockState(Bukkit.createBlockData("minecraft:brown_bed")));
        private static final Map<Direction, net.minecraft.world.level.block.state.BlockState> STATES = new EnumMap<>(Direction.class);
        private static final MethodHandle POS;

        static {
            try {
                MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(net.minecraft.world.entity.LivingEntity.class, MethodHandles.lookup());
                POS = lookup.findVirtual(net.minecraft.world.entity.LivingEntity.class, "setPosToBed",
                        MethodType.methodType(void.class, double.class, net.minecraft.core.BlockPos.class));
                for (Direction facing : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                    STATES.put(facing, (net.minecraft.world.level.block.state.BlockState) BlockStateUtils.blockDataToBlockState(
                            Bukkit.createBlockData("minecraft:brown_bed[facing=" + facing.name().toLowerCase(Locale.ROOT) + ",part=head,occupied=false]")));
                }
            } catch (ReflectiveOperationException error) {
                throw new ExceptionInInitializerError(error);
            }
        }

        static net.minecraft.world.attribute.BedRule rule(Object level, Object pos) {
            return BED.getBedRule((net.minecraft.world.level.Level) level, (net.minecraft.core.BlockPos) pos);
        }

        static boolean destroyOnUse(net.minecraft.world.attribute.BedRule rule) {
            return rule.destroyOnUse();
        }

        static boolean canSleep(net.minecraft.world.attribute.BedRule rule, Object level) {
            return rule.canSleep((net.minecraft.world.level.Level) level);
        }

        static com.mojang.datafixers.util.Either<net.minecraft.world.entity.player.Player.BedSleepingProblem, net.minecraft.util.Unit> sleep(
                Object actor, Direction facing, Object level, Object pos, net.minecraft.world.attribute.BedRule rule) {
            return ((net.minecraft.server.level.ServerPlayer) actor).startSleepInBed(
                    BED, STATES.get(facing), rule, (net.minecraft.core.BlockPos) pos, false);
        }

        static boolean succeeded(com.mojang.datafixers.util.Either<net.minecraft.world.entity.player.Player.BedSleepingProblem, net.minecraft.util.Unit> result) {
            return result.right().isPresent();
        }

        static Component message(com.mojang.datafixers.util.Either<net.minecraft.world.entity.player.Player.BedSleepingProblem, net.minecraft.util.Unit> result) {
            net.minecraft.world.entity.player.Player.BedSleepingProblem problem = result.left().orElse(null);
            if (problem == null) {
                return null;
            }
            net.minecraft.network.chat.Component text = problem.message();
            return text == null ? null : io.papermc.paper.adventure.PaperAdventure.asAdventure(text);
        }

        static void begin(Object raw, Object pos) {
            try {
                net.minecraft.world.entity.LivingEntity living = (net.minecraft.world.entity.LivingEntity) raw;
                Player actor = (Player) living.getBukkitEntity();
                if (actor.isInsideVehicle()) {
                    actor.leaveVehicle();
                }
                net.minecraft.core.BlockPos blockPos = (net.minecraft.core.BlockPos) pos;
                POS.invokeExact(living, 0.25d, blockPos);
                living.setPose(net.minecraft.world.entity.Pose.SLEEPING);
                living.setSleepingPos(blockPos);
                living.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                living.needsSync = true;
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot start CE straw-bed pose", error);
            }
        }

        static void position(Object raw, Object pos) {
            try {
                POS.invokeExact((net.minecraft.world.entity.LivingEntity) raw, 0.25d, (net.minecraft.core.BlockPos) pos);
            } catch (Throwable error) {
                throw new IllegalStateException(error);
            }
        }

        static void wake(Object raw) {
            ((net.minecraft.server.level.ServerPlayer) raw).stopSleepInBed(true, true);
        }
    }
}
