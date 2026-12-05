package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.FirecrackerEffects;
import ict.minesunshineone.addons.util.SourceItems;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.lang.invoke.*;

public final class FirecrackerProjectiles {
    public static final NamespacedKey MARK=new NamespacedKey("kaleidoscope_chinesefood","firecracker_projectile");
    private static final MethodHandle SHOOT=shoot();
    private static final MethodHandle SUPER_HIT=superHit(),HIT_CANCELLED=cancelled();
    private static MethodHandle shoot(){try{return MethodHandles.publicLookup().findVirtual(Class.forName("net.minecraft.world.entity.projectile.Projectile"),"shootFromRotation",MethodType.methodType(void.class,Class.forName("net.minecraft.world.entity.Entity"),float.class,float.class,float.class,float.class,float.class)).asType(MethodType.methodType(void.class,Object.class,Object.class,float.class,float.class,float.class,float.class,float.class));}catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}}
    private static MethodHandle superHit(){try{Class<?> snowball=Class.forName("net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball");return MethodHandles.privateLookupIn(snowball,MethodHandles.lookup()).findSpecial(Class.forName("net.minecraft.world.entity.projectile.Projectile"),"onHit",MethodType.methodType(void.class,Class.forName("net.minecraft.world.phys.HitResult")),snowball).asType(MethodType.methodType(void.class,Object.class,Object.class));}catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}}
    private static MethodHandle cancelled(){try{Class<?> type=Class.forName("net.minecraft.world.entity.projectile.Projectile");return MethodHandles.privateLookupIn(type,MethodHandles.lookup()).findGetter(type,"hitCancelled",boolean.class).asType(MethodType.methodType(boolean.class,Object.class));}catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}}
    private final JavaPlugin plugin;private final Set<UUID> launching=ConcurrentHashMap.newKeySet();
    public FirecrackerProjectiles(JavaPlugin plugin){this.plugin=plugin;}
    public boolean marked(Entity entity){return entity instanceof Snowball&&Byte.valueOf((byte)1).equals(entity.getPersistentDataContainer().get(MARK,PersistentDataType.BYTE));}
    public boolean skipNativeHit(Object raw){var entity=net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getBukkitEntity(raw);return Bukkit.isOwnedByCurrentRegion(entity)&&marked(entity);}
    public boolean launch(Player actor,Object nativeActor,EquipmentSlot slot){
        if(!plugin.isEnabled()||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR||!launching.add(actor.getUniqueId()))return false;
        try{var held=actor.getInventory().getItem(slot);if(!SourceItems.id(held).equals(FirecrackerEffects.ID))return false;var before=held.clone();var origin=actor.getLocation();var spawn=actor.getEyeLocation().subtract(0,.1,0);
            if(!spawn.getWorld().isChunkLoaded(spawn.getBlockX()>>4,spawn.getBlockZ()>>4)||!Bukkit.isOwnedByCurrentRegion(spawn)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,spawn)||!ready(actor,slot,before,origin))return false;
            var projectile=spawn.getWorld().spawn(spawn,Snowball.class,ball->{var item=before.clone();item.setAmount(1);ball.setShooter(actor);ball.setItem(item);ball.getPersistentDataContainer().set(MARK,PersistentDataType.BYTE,(byte)1);try{SHOOT.invokeExact(BukkitAdaptor.adapt(ball).minecraftEntity(),nativeActor,origin.getPitch(),origin.getYaw(),0f,1.5f,1f);}catch(Throwable error){throw new IllegalStateException("Cannot shoot native firecracker",error);}});
            if(!projectile.isValid())return false;var event=new PlayerLaunchProjectileEvent(actor,before.clone(),projectile);boolean accepted=event.callEvent();
            if(!accepted||!projectile.isValid()||!ready(actor,slot,before,origin)){if(Bukkit.isOwnedByCurrentRegion(projectile))projectile.remove();else if(plugin.isEnabled())projectile.getScheduler().run(plugin,task->projectile.remove(),null);return false;}
            if(event.shouldConsume()&&actor.getGameMode()!=GameMode.CREATIVE)actor.getInventory().getItem(slot).setAmount(before.getAmount()-1);return true;
        }finally{launching.remove(actor.getUniqueId());}
    }
    private boolean ready(Player actor,EquipmentSlot slot,org.bukkit.inventory.ItemStack held,Location origin){return plugin.isEnabled()&&Bukkit.isOwnedByCurrentRegion(actor)&&actor.isValid()&&!actor.isDead()&&actor.getGameMode()!=GameMode.SPECTATOR&&actor.getWorld()==origin.getWorld()&&actor.getLocation().distanceSquared(origin)<1e-12&&actor.getInventory().getItem(slot).equals(held);}
    public boolean hit(Object raw,Object result){
        if(!skipNativeHit(raw))return false;var projectile=net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getBukkitEntity(raw);
        try{SUPER_HIT.invokeExact(raw,result);if((boolean)HIT_CANCELLED.invokeExact(raw)||!projectile.isValid())return true;}catch(Throwable error){throw new IllegalStateException("Cannot dispatch native firecracker hit",error);}
        try{FirecrackerEffects.explode(projectile.getLocation());}finally{projectile.remove();}return true;
    }
}
