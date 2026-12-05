package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.bukkit.entity.data.DisplayData;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundSetEntityDataPacketProxy;
import java.lang.invoke.*;
import java.util.*;

/** Cached native reads only; rendering never changes native fish flags, AI or collision. */
final class CroakerNative {
    private static final MethodHandle DATA,GET,ID,VALUE,YAW,DEATH,REMOVED,PACKET_ID,ITEMS,WRITE_ID,PACK;
    private static final Object FLAGS;
    static {
        try {
            var lookup=MethodHandles.publicLookup();var entity=Class.forName("net.minecraft.world.entity.Entity");var living=Class.forName("net.minecraft.world.entity.LivingEntity");var data=Class.forName("net.minecraft.network.syncher.SynchedEntityData");var accessor=Class.forName("net.minecraft.network.syncher.EntityDataAccessor");var value=Class.forName("net.minecraft.network.syncher.SynchedEntityData$DataValue");
            var field=entity.getDeclaredField("DATA_SHARED_FLAGS_ID");field.setAccessible(true);FLAGS=field.get(null);
            DATA=lookup.findVirtual(entity,"getEntityData",MethodType.methodType(data));GET=lookup.findVirtual(data,"get",MethodType.methodType(Object.class,accessor));ID=lookup.findVirtual(value,"id",MethodType.methodType(int.class));VALUE=lookup.findVirtual(value,"value",MethodType.methodType(Object.class));YAW=lookup.findGetter(living,"yBodyRot",float.class);DEATH=lookup.findGetter(living,"deathTime",int.class);
            REMOVED=lookup.findVirtual(entity,"isRemoved",MethodType.methodType(boolean.class));
            var packet=Class.forName("net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket");var buffer=Class.forName("net.minecraft.network.RegistryFriendlyByteBuf");var friendly=Class.forName("net.minecraft.network.FriendlyByteBuf");PACKET_ID=lookup.findVirtual(packet,"id",MethodType.methodType(int.class));ITEMS=lookup.findVirtual(packet,"packedItems",MethodType.methodType(List.class));WRITE_ID=lookup.findVirtual(friendly,"writeVarInt",MethodType.methodType(friendly,int.class));PACK=MethodHandles.privateLookupIn(packet,MethodHandles.lookup()).findStatic(packet,"pack",MethodType.methodType(void.class,List.class,buffer));
        }catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}
    }
    static void warmup(){}
    static byte flags(Object raw){try{return (Byte)GET.invoke(DATA.invoke(raw),FLAGS);}catch(Throwable error){throw new IllegalStateException("Cannot read fish flags",error);}}
    static float yaw(Object raw){try{return (float)YAW.invoke(raw);}catch(Throwable error){throw new IllegalStateException("Cannot read fish body yaw",error);}}
    static int death(Object raw){try{return (int)DEATH.invoke(raw);}catch(Throwable error){throw new IllegalStateException("Cannot read fish death pose",error);}}
    static boolean removed(Object raw){try{return (boolean)REMOVED.invoke(raw);}catch(Throwable error){throw new IllegalStateException("Cannot read fish removal state",error);}}
    static int id(Object value){try{return (int)ID.invoke(value);}catch(Throwable error){throw new IllegalStateException("Cannot read metadata index",error);}}
    static byte flagValue(Object value){try{return (Byte)VALUE.invoke(value);}catch(Throwable error){throw new IllegalStateException("Cannot read metadata byte",error);}}
    static Object flagsPacket(int id,byte flags){var data=new ArrayList<Object>();DisplayData.ItemDisplayData.SharedFlags.addEntityData(flags,data);return ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(id,data);}
    static int packetId(Object packet){try{return (int)PACKET_ID.invoke(packet);}catch(Throwable error){throw new IllegalStateException("Cannot read metadata entity id",error);}}
    @SuppressWarnings("unchecked") static List<Object> values(Object packet){try{return (List<Object>)ITEMS.invoke(packet);}catch(Throwable error){throw new IllegalStateException("Cannot read metadata values",error);}}
    static void write(Object buffer,int id,List<Object> values){try{WRITE_ID.invoke(buffer,id);PACK.invoke(values,buffer);}catch(Throwable error){throw new IllegalStateException("Cannot encode projected metadata",error);}}
    static List<Object> hidden(List<Object> original,byte fallback){
        byte flags=fallback;int index=-1;for(int i=0;i<original.size();i++)if(id(original.get(i))==0){index=i;flags=flagValue(original.get(i));break;}
        if((flags&0x20)!=0)return original;
        var result=new ArrayList<Object>(original);var flag=new ArrayList<Object>();DisplayData.ItemDisplayData.SharedFlags.addEntityData((byte)(flags|0x20),flag);if(index<0)result.add(flag.getFirst());else result.set(index,flag.getFirst());return result;
    }
}
