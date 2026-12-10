package ict.minesunshineone.addons.item;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** No entity scans/timers: only equipped holders enter the native movement callbacks. */
public final class WalkerEnchantments implements Listener,AutoCloseable {
    private static final int[][] LAVA_OFFSETS={{1,0,1},{1,0,0},{1,-1,0},{1,0,-1},{0,0,1},{0,0,0},{0,-1,0},{0,0,-1},{-1,0,1},{-1,0,0},{-1,-1,0},{-1,0,-1}};
    private static final MethodHandle COLLIDE = bindCollide();
    private final boolean lava;private final Enchantment enchantment;private final WalkerHooks hooks;
    private final Map<UUID,LivingEntity> holders=new ConcurrentHashMap<>();
    private volatile boolean closed;

    private static MethodHandle bindCollide() {
        try {
            Method nativeCollide = Entity.class.getDeclaredMethod("collideWithShapes", Vec3.class, AABB.class, List.class);
            nativeCollide.setAccessible(true);
            return MethodHandles.lookup().unreflect(nativeCollide);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    public WalkerEnchantments(JavaPlugin plugin,boolean lava){
        this.lava=lava;enchantment=Objects.requireNonNull(Registry.ENCHANTMENT.get(new NamespacedKey(lava?"kaleidoscope_nether":"kaleidoscope_end",lava?"lava_walker":"void_walker")));
        hooks=new WalkerHooks(plugin.getName(),lava);
    }
    public boolean active(){return !closed&&!holders.isEmpty();}
    private void update(LivingEntity actor){if(closed||!Bukkit.isOwnedByCurrentRegion(actor))return;var gear=actor.getEquipment();var boots=gear==null?null:gear.getBoots();if(boots!=null&&boots.getEnchantmentLevel(enchantment)>0)holders.put(actor.getUniqueId(),actor);else holders.remove(actor.getUniqueId());}
    @EventHandler public void equipment(EntityEquipmentChangedEvent event){if(event.getEquipmentChanges().containsKey(EquipmentSlot.FEET))update(event.getEntity());}
    @EventHandler public void added(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent event){if(event.getEntity() instanceof LivingEntity actor)update(actor);}
    @EventHandler public void loaded(EntitiesLoadEvent event){for(var entity:event.getEntities())if(entity instanceof LivingEntity actor)update(actor);}
    @EventHandler public void removed(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent event){holders.remove(event.getEntity().getUniqueId());}
    private Block loaded(World world,int x,int y,int z){return world.isChunkLoaded(x>>4,z>>4)&&Bukkit.isOwnedByCurrentRegion(world,x>>4,z>>4)?world.getBlockAt(x,y,z):null;}
    public Object modify(Object nativeActor,Object input){
        Entity entity = (Entity) nativeActor;
        LivingEntity actor=holders.get(entity.getUUID());if(actor==null||closed||!Bukkit.isOwnedByCurrentRegion(actor))return null;
        Location location=actor.getLocation();World world=location.getWorld();
        if(input instanceof String action){
            if(action.equals("jump")){var below=loaded(world,location.getBlockX(),(int)Math.floor(location.getY()-.3),location.getBlockZ());return !lava&&below!=null&&below.getType().isAir()?Boolean.TRUE:null;}
            if(lava&&!actor.isSneaking()){
                var velocity=actor.getVelocity();boolean in=actor.isInLava();var below=loaded(world,location.getBlockX(),(int)Math.floor(location.getY()-.2),location.getBlockZ());boolean ground=actor.isOnGround()&&below!=null&&below.getType()==Material.LAVA;
                if(in&&velocity.getY()<.3)actor.setVelocity(velocity.clone().add(new org.bukkit.util.Vector(0,.1,0)));
                if((in||ground)&&velocity.lengthSquared()>.0001&&actor.getTicksLived()%5==0)world.spawnParticle(Particle.LAVA,location.add(0,.1,0),3,.2,.1,.2,1.5);
            }
            return null;
        }
        if(actor.isSneaking())return null;
        Vec3 movement = (Vec3) input;
        try{
            if(!lava){
                int belowY=(int)Math.floor(location.getY()-.3);Block below=loaded(world,location.getBlockX(),belowY,location.getBlockZ());if(below==null||!below.getType().isAir())return null;
                VoxelShape cube=Shapes.block().move(location.getBlockX(),belowY,location.getBlockZ());return COLLIDE.invoke(movement,entity.getBoundingBox(),List.of(cube));
            }
            if(movement.y>0)return null;double highest=movement.y;var expanded=actor.getBoundingBox().expand(.5);boolean found=false;
            for(int[] offset:LAVA_OFFSETS){int bx=location.getBlockX()+offset[0],by=location.getBlockY()+offset[1],bz=location.getBlockZ()+offset[2];Block block=loaded(world,bx,by,bz);if(block==null||block.getType()!=Material.LAVA)continue;
                double height=(8-(((Levelled)block.getBlockData()).getLevel()&7))/9d;
                if(expanded.overlaps(new org.bukkit.util.BoundingBox(bx,by+height,bz,bx+1,by+height+1,bz+1))&&highest<by+height-location.getY()){highest=by+height-location.getY();found=true;}
            }
            if(!found)return null;actor.setFallDistance(0);entity.setOnGround(true);return new Vec3(movement.x,highest,movement.z);
        }catch(Throwable error){throw new IllegalStateException("Cannot apply source walker movement",error);}
    }
    @Override public void close(){closed=true;HandlerList.unregisterAll(this);holders.clear();hooks.close();}
}
