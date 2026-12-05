package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.world.BlockPos;
import org.bukkit.Location;
import java.lang.invoke.*;
import java.util.concurrent.ThreadLocalRandom;

/** Bind once; native movement retains collision and avoids Bukkit's forced velocity packets. */
public final class LanternNative {
    private static final MethodHandle DIMENSIONS,PHYSICS,BUILDING,BOX,SET_BOX,VELOCITY,X,Y,Z,SET_VELOCITY,MOVE,REMOVE,EVENT,SOURCE_LEVEL,SOURCE_POS,SOURCE_CONTAINER,BLOCK_ENTITY,SHRINK;
    private static final Object SIZE,SELF;
    static{try{
        var lookup=MethodHandles.lookup();var entity=Class.forName("net.minecraft.world.entity.Entity");var dimensions=Class.forName("net.minecraft.world.entity.EntityDimensions");var box=Class.forName("net.minecraft.world.phys.AABB");var vec=Class.forName("net.minecraft.world.phys.Vec3");var mover=Class.forName("net.minecraft.world.entity.MoverType");var pos=Class.forName("net.minecraft.core.BlockPos");var source=Class.forName("net.minecraft.core.dispenser.BlockSource");
        var privateEntity=MethodHandles.privateLookupIn(entity,lookup);DIMENSIONS=privateEntity.findSetter(entity,"dimensions",dimensions).asType(MethodType.methodType(void.class,Object.class,Object.class));
        PHYSICS=lookup.findSetter(entity,"noPhysics",boolean.class).asType(MethodType.methodType(void.class,Object.class,boolean.class));BUILDING=lookup.findSetter(entity,"blocksBuilding",boolean.class).asType(MethodType.methodType(void.class,Object.class,boolean.class));
        BOX=privateEntity.findVirtual(entity,"makeBoundingBox",MethodType.methodType(box)).asType(MethodType.methodType(Object.class,Object.class));SET_BOX=lookup.findVirtual(entity,"setBoundingBox",MethodType.methodType(void.class,box)).asType(MethodType.methodType(void.class,Object.class,Object.class));
        SIZE=lookup.findStatic(dimensions,"fixed",MethodType.methodType(dimensions,float.class,float.class)).invoke(.5f,1f);SELF=mover.getField("SELF").get(null);
        VELOCITY=lookup.findVirtual(entity,"getDeltaMovement",MethodType.methodType(vec)).asType(MethodType.methodType(Object.class,Object.class));
        X=lookup.findGetter(vec,"x",double.class).asType(MethodType.methodType(double.class,Object.class));Y=lookup.findGetter(vec,"y",double.class).asType(MethodType.methodType(double.class,Object.class));Z=lookup.findGetter(vec,"z",double.class).asType(MethodType.methodType(double.class,Object.class));
        SET_VELOCITY=lookup.findVirtual(entity,"setDeltaMovement",MethodType.methodType(void.class,double.class,double.class,double.class)).asType(MethodType.methodType(void.class,Object.class,double.class,double.class,double.class));
        MOVE=lookup.findVirtual(entity,"move",MethodType.methodType(void.class,mover,vec)).asType(MethodType.methodType(void.class,Object.class,Object.class,Object.class));
        REMOVE=lookup.findVirtual(Class.forName("net.minecraft.world.level.LevelWriter"),"removeBlock",MethodType.methodType(boolean.class,pos,boolean.class)).asType(MethodType.methodType(boolean.class,Object.class,Object.class,boolean.class));
        EVENT=lookup.findVirtual(Class.forName("net.minecraft.world.level.LevelAccessor"),"levelEvent",MethodType.methodType(void.class,int.class,pos,int.class)).asType(MethodType.methodType(void.class,Object.class,int.class,Object.class,int.class));
        SOURCE_LEVEL=lookup.findVirtual(source,"level",MethodType.methodType(Class.forName("net.minecraft.server.level.ServerLevel"))).asType(MethodType.methodType(Object.class,Object.class));SOURCE_POS=lookup.findVirtual(source,"pos",MethodType.methodType(pos)).asType(MethodType.methodType(Object.class,Object.class));
        SOURCE_CONTAINER=lookup.findVirtual(source,"blockEntity",MethodType.methodType(Class.forName("net.minecraft.world.level.block.entity.DispenserBlockEntity"))).asType(MethodType.methodType(Object.class,Object.class));BLOCK_ENTITY=lookup.findVirtual(Class.forName("net.minecraft.world.level.BlockGetter"),"getBlockEntity",MethodType.methodType(Class.forName("net.minecraft.world.level.block.entity.BlockEntity"),pos)).asType(MethodType.methodType(Object.class,Object.class,Object.class));
        SHRINK=lookup.findVirtual(Class.forName("net.minecraft.world.item.ItemStack"),"shrink",MethodType.methodType(void.class,int.class)).asType(MethodType.methodType(void.class,Object.class,int.class));
    }catch(Throwable error){throw new ExceptionInInitializerError(error);}}
    private LanternNative(){}
    public static void bind(){}
    public static void geometry(Object raw){try{DIMENSIONS.invokeExact(raw,SIZE);PHYSICS.invokeExact(raw,false);BUILDING.invokeExact(raw,true);SET_BOX.invokeExact(raw,(Object)BOX.invokeExact(raw));}catch(Throwable error){throw new IllegalStateException("Cannot apply lantern dimensions",error);}}
    public static void velocity(Object raw,double x,double y,double z){try{SET_VELOCITY.invokeExact(raw,x,y,z);}catch(Throwable error){throw new IllegalStateException("Cannot set lantern motion",error);}}
    public static void move(Object raw,double riseSpeed){try{
        Object velocity=(Object)VELOCITY.invokeExact(raw);double x=(double)X.invokeExact(velocity),y=LanternMotion.accelerate((double)Y.invokeExact(velocity),riseSpeed),z=(double)Z.invokeExact(velocity);
        SET_VELOCITY.invokeExact(raw,x,y,z);MOVE.invokeExact(raw,SELF,(Object)VELOCITY.invokeExact(raw));velocity=(Object)VELOCITY.invokeExact(raw);x=(double)X.invokeExact(velocity);y=(double)Y.invokeExact(velocity);z=(double)Z.invokeExact(velocity);
        var random=ThreadLocalRandom.current();if(random.nextFloat()<.05f){x+=(random.nextFloat()-.5f)*.02;z+=(random.nextFloat()-.5f)*.02;}SET_VELOCITY.invokeExact(raw,x*.95,y*.98,z*.95);
    }catch(Throwable error){throw new IllegalStateException("Cannot move native lantern",error);}}
    public static boolean remove(Location at){try{return (boolean)REMOVE.invokeExact(BukkitAdaptor.adapt(at.getWorld()).minecraftWorld(),LocationUtils.toBlockPos(new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ())),false);}catch(Throwable error){throw new IllegalStateException("Cannot clear lantern ceiling",error);}}
    public static void launchSound(Location at){try{EVENT.invokeExact(BukkitAdaptor.adapt(at.getWorld()).minecraftWorld(),1009,LocationUtils.toBlockPos(new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ())),0);}catch(Throwable error){throw new IllegalStateException("Cannot play source lantern event",error);}}
    public static Location source(Object source){try{var level=(Object)SOURCE_LEVEL.invokeExact(source);var pos=LocationUtils.fromBlockPos((Object)SOURCE_POS.invokeExact(source));return new Location(net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy.INSTANCE.getWorld(level),pos.x(),pos.y(),pos.z());}catch(Throwable error){throw new IllegalStateException("Cannot read dispenser source",error);}}
    public static Object blockEntity(Location at){try{return (Object)BLOCK_ENTITY.invokeExact(BukkitAdaptor.adapt(at.getWorld()).minecraftWorld(),LocationUtils.toBlockPos(new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ())));}catch(Throwable error){throw new IllegalStateException("Cannot inspect lantern target",error);}}
    public static Object sourceItem(Object source,int slot){try{return net.momirealms.craftengine.proxy.minecraft.world.ContainerProxy.INSTANCE.getItem((Object)SOURCE_CONTAINER.invokeExact(source),slot);}catch(Throwable error){throw new IllegalStateException("Cannot read lantern source slot",error);}}
    public static boolean sourceOwns(Object source,Object stack,int slot){try{return (Object)SOURCE_CONTAINER.invokeExact(source)==(Object)BLOCK_ENTITY.invokeExact((Object)SOURCE_LEVEL.invokeExact(source),(Object)SOURCE_POS.invokeExact(source))&&sourceItem(source,slot)==stack;}catch(Throwable error){throw new IllegalStateException("Cannot recheck lantern dispenser",error);}}
    public static int sourceSlot(Object source,Object stack){for(int slot=0;slot<9;slot++)if(sourceOwns(source,stack,slot))return slot;return -1;}
    public static void consume(Object raw){try{SHRINK.invokeExact(raw,1);}catch(Throwable error){throw new IllegalStateException("Cannot consume lantern source item",error);}}
}
