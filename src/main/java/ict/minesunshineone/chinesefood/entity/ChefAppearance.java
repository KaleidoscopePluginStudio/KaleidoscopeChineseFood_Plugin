package ict.minesunshineone.chinesefood.entity;

import ict.minesunshineone.chinesefood.bootstrap.ChefRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerDataHolder;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;

import java.lang.instrument.Instrumentation;
import java.nio.ByteBuffer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Visual-only side channel. Unmodified clients still receive the existing butcher wire fallback. */
public final class ChefAppearance implements AutoCloseable {
    private static final Identifier CHANNEL = Identifier.fromNamespaceAndPath("ict_kaleidoscope", "chef_appearance/tracked_v1");
    private static final ResourceKey<net.minecraft.world.entity.npc.villager.VillagerProfession> CHEF =
            ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.parse(ChefRegistry.CHEF_ID));
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private volatile boolean closed;
    public final BiConsumer<Entity, VillagerData> changed = this::professionChanged;
    public final Function<Entity, ClientboundCustomPayloadPacket> pairing = this::pairingPacket;

    public ChefAppearance() {
        Instrumentation current;
        try { current = ByteBuddyAgent.getInstrumentation(); }
        catch (IllegalStateException missing) { current = ByteBuddyAgent.install(); }
        agent = current;
        var classes = Set.of(Villager.class.getName(), ZombieVillager.class.getName(), ServerEntity.class.getName());
        // Load the setters and native tracker before verifying all three transformations.
        try { ServerEntity.class.getDeclaredMethod("sendPairingData", ServerPlayer.class, Consumer.class); }
        catch (NoSuchMethodException e) { throw new IllegalStateException("Missing native chef pairing method", e); }
        try { for (String name : classes) Class.forName(name, false, Entity.class.getClassLoader()); }
        catch (ClassNotFoundException error) { throw new IllegalStateException("Missing villager appearance class", error); }
        var applied = ConcurrentHashMap.<String>newKeySet();
        var failure = new AtomicReference<Throwable>();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }
                    @Override public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module,
                                                           boolean loaded, DynamicType dynamic) { applied.add(type.getName()); }
                })
                .type(namedOneOf(classes.toArray(String[]::new)))
                .transform((builder, type, loader, module, domain) -> type.getName().equals(ServerEntity.class.getName())
                        ? builder.visit(Advice.to(NativePairing.class).on(named("sendPairingData")
                                .and(takesArguments(ServerPlayer.class, Consumer.class))))
                        : builder.visit(Advice.to(ProfessionChange.class)
                                .on(named("setVillagerData").and(takesArguments(VillagerData.class)))))
                .installOn(agent);
        if (failure.get() != null || !applied.equals(classes)) {
            transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            var missing = new java.util.TreeSet<>(classes);
            missing.removeAll(applied);
            throw new IllegalStateException("Cannot bind chef appearance; missing transformations: " + missing, failure.get());
        }
    }

    private static boolean chef(VillagerData data) { return data != null && data.profession().is(CHEF); }

    private ClientboundCustomPayloadPacket pairingPacket(Entity actor) {
        if (closed || actor.isRemoved() || !(actor instanceof VillagerDataHolder holder)
                || !chef(holder.getVillagerData())) return null;
        return update(actor, true);
    }

    private void professionChanged(Entity actor, VillagerData before) {
        if (closed || !actor.valid || !(actor.level() instanceof ServerLevel level)
                || !Bukkit.isOwnedByCurrentRegion(actor.getBukkitEntity())) return;
        boolean active = chef(((VillagerDataHolder) actor).getVillagerData());
        if (active != chef(before)) level.getChunkSource().sendToTrackingPlayers(actor, update(actor, active));
    }

    private static ClientboundCustomPayloadPacket update(Entity actor, boolean active) {
        var id = actor.getUUID();
        return payload(ByteBuffer.allocate(21).putInt(actor.getId()).putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits()).put((byte) (active ? 1 : 0)).array());
    }

    private static ClientboundCustomPayloadPacket payload(byte[] body) {
        return new ClientboundCustomPayloadPacket(new DiscardedPayload(CHANNEL, body));
    }

    @Override public void close() {
        closed = true;
        try {
            var reset = payload(new byte[0]);
            for (var player : Bukkit.getOnlinePlayers())
                if (BukkitAdaptor.adapt(player).minecraftEntity() instanceof ServerPlayer peer && peer.connection != null)
                    peer.connection.send(reset);
        } finally { transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION); }
    }

    public static final class NativePairing {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void append(@Advice.FieldValue("entity") Entity actor, @Advice.Argument(1) Consumer packets) {
            if (!(actor instanceof VillagerDataHolder) || actor.isRemoved()) return;
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if (plugin instanceof Function getter && getter.apply("ictChefAppearancePairing") instanceof Function callback
                    && callback.apply(actor) instanceof ClientboundCustomPayloadPacket payload) {
                // This stays inside the native bundle, behind that actor's spawn and initial metadata.
                packets.accept(payload);
            }
        }
    }

    public static final class ProfessionChange {
        @Advice.OnMethodEnter
        public static VillagerData old(@Advice.This VillagerDataHolder actor) { return actor.getVillagerData(); }

        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void updated(@Advice.This Entity actor, @Advice.Enter VillagerData before,
                                   @Advice.Argument(0) VillagerData proposed) {
            if (!actor.valid || before == null || before.profession() == proposed.profession()) return;
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeChineseFoodPlugin");
            if (plugin instanceof Function getter && getter.apply("ictChefAppearance") instanceof BiConsumer callback)
                callback.accept(actor, before);
        }
    }
}
