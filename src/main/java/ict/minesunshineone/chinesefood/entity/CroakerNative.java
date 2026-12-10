package ict.minesunshineone.chinesefood.entity;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.momirealms.craftengine.bukkit.entity.data.DisplayData;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundSetEntityDataPacketProxy;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Direct native reads; reflection is retained only for private DATA_SHARED_FLAGS_ID and packet packing. */
final class CroakerNative {
    private static final EntityDataAccessor<Byte> FLAGS;
    private static final MethodHandle PACK;

    static {
        try {
            Field field = Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            EntityDataAccessor<Byte> flags = (EntityDataAccessor<Byte>) field.get(null);
            FLAGS = flags;
            PACK = MethodHandles.privateLookupIn(ClientboundSetEntityDataPacket.class, MethodHandles.lookup())
                    .findStatic(ClientboundSetEntityDataPacket.class, "pack",
                            MethodType.methodType(void.class, List.class, RegistryFriendlyByteBuf.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    static void warmup() { }

    static byte flags(Object raw) {
        return ((Entity) raw).getEntityData().get(FLAGS);
    }

    static float yaw(Object raw) {
        return ((LivingEntity) raw).yBodyRot;
    }

    static int death(Object raw) {
        return ((LivingEntity) raw).deathTime;
    }

    static boolean removed(Object raw) {
        return ((Entity) raw).isRemoved();
    }

    static int id(Object value) {
        return ((SynchedEntityData.DataValue<?>) value).id();
    }

    static byte flagValue(Object value) {
        return (Byte) ((SynchedEntityData.DataValue<?>) value).value();
    }

    static Object flagsPacket(int id, byte flags) {
        List<Object> data = new ArrayList<>();
        DisplayData.ItemDisplayData.SharedFlags.addEntityData(flags, data);
        return ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(id, data);
    }

    static int packetId(Object packet) {
        return ((ClientboundSetEntityDataPacket) packet).id();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static List<Object> values(Object packet) {
        return (List) ((ClientboundSetEntityDataPacket) packet).packedItems();
    }

    static void write(Object buffer, int id, List<Object> values) {
        try {
            RegistryFriendlyByteBuf buf = (RegistryFriendlyByteBuf) buffer;
            buf.writeVarInt(id);
            PACK.invokeExact(values, buf);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot encode projected metadata", error);
        }
    }

    static List<Object> hidden(List<Object> original, byte fallback) {
        byte flags = fallback;
        int index = -1;
        for (int i = 0; i < original.size(); i++) {
            if (id(original.get(i)) == 0) {
                index = i;
                flags = flagValue(original.get(i));
                break;
            }
        }
        if ((flags & 0x20) != 0) {
            return original;
        }
        List<Object> result = new ArrayList<>(original);
        List<Object> flag = new ArrayList<>();
        DisplayData.ItemDisplayData.SharedFlags.addEntityData((byte) (flags | 0x20), flag);
        if (index < 0) {
            result.add(flag.getFirst());
        } else {
            result.set(index, flag.getFirst());
        }
        return result;
    }
}
