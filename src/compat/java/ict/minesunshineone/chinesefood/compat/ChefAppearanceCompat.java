package ict.minesunshineone.chinesefood.compat;

import io.netty.buffer.Unpooled;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.IdentifierCompat;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.common.ClientboundCustomPayloadPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.common.custom.DiscardedPayloadProxy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Visual-only side channel. Unmodified clients still receive the existing butcher wire fallback. */
final class ChefAppearanceCompat implements AutoCloseable {
    static final String KEY_PAIRING = "chinesefood:chef_appearance_pairing";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface TargetClass { }

    private static final Object CHANNEL = IdentifierCompat.of("ict_kaleidoscope", "chef_appearance/tracked_v1");
    private static final MethodHandle SEND_TO_TRACKING;

    static {
        try {
            Method sendMethod = null;
            for (String candidate : new String[] {"sendToTrackingPlayers", "broadcast"}) {
                try {
                    sendMethod = ServerChunkCache.class.getMethod(candidate, Entity.class, Packet.class);
                    break;
                } catch (NoSuchMethodException ignored) {
                    // try next MC version name
                }
            }
            if (sendMethod == null) {
                throw new NoSuchMethodException("ServerChunkCache.sendToTrackingPlayers / broadcast");
            }
            SEND_TO_TRACKING = MethodHandles.publicLookup().unreflect(sendMethod)
                    .asType(MethodType.methodType(void.class, ServerChunkCache.class, Entity.class, Packet.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private final Object chefValue;
    private final NativeHookInstaller.InstalledHook hook;
    private final ClassLoader serverLoader;
    private final int pairingSlot;
    private volatile boolean closed;
    private final BiConsumer<Object, Object> changed = this::professionChanged;
    private final Function<Object, Object> pairing = this::pairingPacket;
    private final Function<Object, Object> readData = VillagerDataCompat::getVillagerData;
    private final Object[] callbacks = new Object[] { this.pairing, this.readData, this.changed };

    ChefAppearanceCompat() {
        ChefRegistryCompat.loadExisting();
        this.chefValue = ChefRegistryCompat.chefValue();
        this.serverLoader = Entity.class.getClassLoader();
        String villagerName = EntityClassResolver.villager().getName();
        String zombieVillagerName = EntityClassResolver.zombieVillager().getName();
        String serverEntityName = ServerEntity.class.getName();
        Set<String> classes = Set.of(villagerName, zombieVillagerName, serverEntityName);
        try {
            ServerEntity.class.getDeclaredMethod("sendPairingData", ServerPlayer.class, Consumer.class);
        } catch (NoSuchMethodException error) {
            throw new IllegalStateException("Missing native chef pairing method", error);
        }
        this.pairingSlot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_PAIRING);
        NativeHookInstaller.bindSlot(this.serverLoader, this.pairingSlot, this.callbacks);
        Class<?> holderInterface = VillagerDataCompat.holderInterface();
        try {
            this.hook = NativeHookInstaller.retransform(
                    "chinesefood:chef_appearance",
                    namedOneOf(classes.toArray(String[]::new)),
                    classes.size(),
                    (builder, type, loader, module, domain) -> type.getName().equals(serverEntityName)
                            ? builder.visit(Advice.withCustomMapping()
                                    .bind(HookSlot.class, this.pairingSlot)
                                    .bind(TargetClass.class, holderInterface)
                                    .to(NativePairing.class)
                                    .on(named("sendPairingData")
                                            .and(takesArguments(ServerPlayer.class, Consumer.class))))
                            : builder.visit(Advice.withCustomMapping()
                                    .bind(HookSlot.class, this.pairingSlot)
                                    .to(ProfessionChange.class)
                                    .on(named("setVillagerData").and(takesArguments(1)))));
        } catch (Throwable error) {
            unbind();
            throw error;
        }
    }

    private boolean isChef(Object villagerData) {
        return villagerData != null && VillagerDataCompat.professionValue(villagerData) == this.chefValue;
    }

    private Object pairingPacket(Object rawActor) {
        if (this.closed || !(rawActor instanceof Entity actor) || actor.isRemoved()
                || !VillagerDataCompat.isDataHolder(actor)
                || !isChef(VillagerDataCompat.getVillagerData(actor))) {
            return null;
        }
        return update(actor, true);
    }

    private void professionChanged(Object rawActor, Object before) {
        if (this.closed || !(rawActor instanceof Entity actor) || !actor.valid
                || !(actor.level() instanceof ServerLevel level)
                || !Bukkit.isOwnedByCurrentRegion(actor.getBukkitEntity())) {
            return;
        }
        Object after = VillagerDataCompat.getVillagerData(actor);
        boolean active = isChef(after);
        if (active != isChef(before)) {
            try {
                SEND_TO_TRACKING.invokeExact(level.getChunkSource(), actor, (Packet<?>) update(actor, active));
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot broadcast chef appearance packet", error);
            }
        }
    }

    private static ClientboundCustomPayloadPacket update(Entity actor, boolean active) {
        UUID id = actor.getUUID();
        byte[] body = ByteBuffer.allocate(21)
                .putInt(actor.getId())
                .putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits())
                .put((byte) (active ? 1 : 0))
                .array();
        return payload(body);
    }

    private static ClientboundCustomPayloadPacket payload(byte[] body) {
        Object discarded = DiscardedPayloadProxy.CONSTRUCTOR.newInstance(
                CHANNEL, DiscardedPayloadProxy.PAPER_PATCH ? body : Unpooled.wrappedBuffer(body));
        return (ClientboundCustomPayloadPacket) ClientboundCustomPayloadPacketProxy.INSTANCE.newInstance(discarded);
    }

    private void unbind() {
        NativeHookInstaller.unbindSlot(this.serverLoader, this.pairingSlot, this.callbacks);
    }

    @Override
    public void close() {
        this.closed = true;
        unbind();
        try {
            ClientboundCustomPayloadPacket reset = payload(new byte[0]);
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (BukkitAdaptor.adapt(player).minecraftEntity() instanceof ServerPlayer peer && peer.connection != null) {
                    peer.connection.send(reset);
                }
            }
        } finally {
            this.hook.close();
        }
    }

    public static final class NativePairing {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void append(@Advice.FieldValue("entity") Object actor,
                                  @Advice.Argument(1) Consumer packets,
                                  @HookSlot int slot,
                                  @TargetClass Class<?> holderInterface) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || !holderInterface.isInstance(actor)) {
                return;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            if (callbacks instanceof Object[] table && table[0] instanceof Function function) {
                Object packet = function.apply(actor);
                if (packet != null) {
                    packets.accept(packet);
                }
            }
        }
    }

    public static final class ProfessionChange {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static Object old(@Advice.This Object actor, @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            return callbacks instanceof Object[] table && table[1] instanceof Function reader ? reader.apply(actor) : null;
        }

        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void updated(@Advice.This Object actor, @Advice.Enter Object before, @HookSlot int slot) {
            if (before == null || (NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object callbacks = NativeHookRegistry.getSlot(slot);
            if (callbacks instanceof Object[] table && table[2] instanceof BiConsumer consumer) {
                consumer.accept(actor, before);
            }
        }
    }
}
