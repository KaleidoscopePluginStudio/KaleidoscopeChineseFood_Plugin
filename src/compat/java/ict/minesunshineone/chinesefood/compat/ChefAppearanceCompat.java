package ict.minesunshineone.chinesefood.compat;

import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.IdentifierCompat;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Visual-only side channel. Unmodified clients still receive the existing butcher wire fallback. */
final class ChefAppearanceCompat implements AutoCloseable {
    static final String KEY_PAIRING = "chinesefood:chef_appearance_pairing";
    static final String KEY_CHANGED = "chinesefood:chef_appearance_changed";
    static final String KEY_READ_DATA = "chinesefood:chef_appearance_read_data";

    private static final Object CHANNEL = IdentifierCompat.of("ict_kaleidoscope", "chef_appearance/tracked_v1");
    private static final Constructor<?> DISCARDED_CTOR;
    private static final MethodHandle SEND_TO_TRACKING;

    static {
        try {
            DISCARDED_CTOR = DiscardedPayload.class.getConstructor(IdentifierCompat.nativeClass(), byte[].class);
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
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final ClassLoader serverLoader;
    private volatile boolean closed;
    private final BiConsumer<Object, Object> changed = this::professionChanged;
    private final Function<Object, Object> pairing = this::pairingPacket;
    private final Function<Object, Object> readData = VillagerDataCompat::getVillagerData;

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
        NativeHookInstaller.bind(this.serverLoader, KEY_PAIRING, this.pairing);
        NativeHookInstaller.bind(this.serverLoader, KEY_CHANGED, this.changed);
        NativeHookInstaller.bind(this.serverLoader, KEY_READ_DATA, this.readData);
        this.agent = NativeHookInstaller.instrumentation();
        Set<String> applied = ConcurrentHashMap.newKeySet();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        this.transformer = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }

                    @Override
                    public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module,
                                                 boolean loaded, DynamicType dynamic) {
                        applied.add(type.getName());
                    }
                })
                .type(namedOneOf(classes.toArray(String[]::new)))
                .transform((builder, type, loader, module, domain) -> type.getName().equals(serverEntityName)
                        ? builder.visit(Advice.to(NativePairing.class).on(named("sendPairingData")
                                .and(takesArguments(ServerPlayer.class, Consumer.class))))
                        : builder.visit(Advice.to(ProfessionChange.class)
                                .on(named("setVillagerData").and(takesArguments(1)))))
                .installOn(this.agent);
        if (failure.get() != null || !applied.equals(classes)) {
            unbind();
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            Set<String> missing = new TreeSet<>(classes);
            missing.removeAll(applied);
            throw new IllegalStateException("Cannot bind chef appearance; missing transformations: " + missing, failure.get());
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
        try {
            return new ClientboundCustomPayloadPacket((CustomPacketPayload) DISCARDED_CTOR.newInstance(CHANNEL, body));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot construct chef appearance payload", error);
        }
    }

    private void unbind() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_PAIRING, this.pairing);
        NativeHookInstaller.unbind(this.serverLoader, KEY_CHANGED, this.changed);
        NativeHookInstaller.unbind(this.serverLoader, KEY_READ_DATA, this.readData);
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
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
        }
    }

    public static final class NativePairing {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void append(@Advice.FieldValue("entity") Object actor, @Advice.Argument(1) Consumer packets) {
            if (actor == null) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:chef_appearance_pairing");
            if (callback instanceof Function function) {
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
        public static Object old(@Advice.This Object actor) {
            Object callback = NativeHookRegistry.get("chinesefood:chef_appearance_read_data");
            return callback instanceof Function reader ? reader.apply(actor) : null;
        }

        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void updated(@Advice.This Object actor, @Advice.Enter Object before) {
            if (before == null) {
                return;
            }
            Object callback = NativeHookRegistry.get("chinesefood:chef_appearance_changed");
            if (callback instanceof BiConsumer consumer) {
                consumer.accept(actor, before);
            }
        }
    }
}
