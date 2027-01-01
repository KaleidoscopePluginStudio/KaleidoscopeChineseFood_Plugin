package ict.minesunshineone.chinesefood.block.entity.render;

import net.kaleidoscope.lib.compat.PacketTransport;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.momirealms.craftengine.bukkit.entity.data.DisplayData;
import net.momirealms.craftengine.bukkit.util.ComponentUtils;
import net.momirealms.craftengine.bukkit.util.EntityUtils;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.entity.culling.ViewRangeCullable;
import net.momirealms.craftengine.core.entity.player.Player;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundAddEntityPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundSetEntityDataPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityTypesProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.Vec3Proxy;
import org.bukkit.plugin.Plugin;
import org.joml.Vector3f;

/**
 * One tracked frame per owner; at most thirteen virtual labels, with frustum bounds,
 * ViewRangeCullable support, and in-place metadata updates when layout is unchanged.
 */
public final class BannerTextDisplay implements BlockEntityElement, ViewRangeCullable {
    private static final float DISPLAY_WIDTH = 1.2f;
    private static final float DISPLAY_HEIGHT = 1.2f;
    private static final float DEFAULT_VIEW_RANGE = 0.6f;

    public record Label(Component text, float x, float y, float z, float yaw, boolean glow) {
        boolean samePlacement(Label other) {
            return Float.compare(this.x, other.x) == 0
                    && Float.compare(this.y, other.y) == 0
                    && Float.compare(this.z, other.z) == 0
                    && Float.compare(this.yaw, other.yaw) == 0;
        }
    }

    private record Frame(List<Label> labels, int[] entityIds, List<Object> spawnPackets, List<Object> updatePackets) {
        boolean sameLayout(Frame other) {
            if (other == null || this.labels.size() != other.labels.size()) {
                return false;
            }
            for (int i = 0; i < this.labels.size(); i++) {
                if (!this.labels.get(i).samePlacement(other.labels.get(i))) {
                    return false;
                }
            }
            return true;
        }
    }

    private record Viewer(Player player, Frame sent, boolean culled) { }

    private static final Map<UUID, Set<BannerTextDisplay>> BY_PLAYER = new ConcurrentHashMap<>();
    private static final Map<Plugin, Set<BannerTextDisplay>> BY_OWNER = new ConcurrentHashMap<>();

    private final Plugin plugin;
    private final BlockPos pos;
    private final List<Integer> ids = new ArrayList<>();
    private final List<UUID> uuids = new ArrayList<>();
    private volatile Object remove;
    private List<Label> labels = List.of();
    private final Map<UUID, Viewer> viewers = new ConcurrentHashMap<>();
    private volatile Frame frame;
    private volatile boolean active;

    public BannerTextDisplay(Plugin plugin, BlockPos pos) {
        this.plugin = plugin;
        this.pos = pos;
    }

    private static Object text(Component text) {
        return ComponentUtils.jsonToMinecraft(GsonComponentSerializer.gson().serialize(text));
    }

    public void publish(Component text, Vector3f offset, float yaw, boolean glow) {
        publish(text == null ? List.of() : List.of(new Label(text, offset.x, offset.y, offset.z, yaw, glow)));
    }

    public void publish(List<Label> nextLabels) {
        if (nextLabels.size() > 13) {
            throw new IllegalArgumentException("Wall text label limit");
        }
        if (this.labels.equals(nextLabels)) {
            return;
        }
        this.labels = List.copyOf(nextLabels);
        if (this.labels.isEmpty()) {
            if (this.frame == null) {
                return;
            }
            this.frame = null;
            reconcile();
            return;
        }
        if (this.ids.size() < this.labels.size()) {
            while (this.ids.size() < this.labels.size()) {
                this.ids.add(EntityUtils.ENTITY_COUNTER.incrementAndGet());
                this.uuids.add(UUID.randomUUID());
            }
            this.remove = ClientboundRemoveEntitiesPacketProxy.INSTANCE.newInstance(
                    IntList.of(this.ids.stream().mapToInt(Integer::intValue).toArray()));
        }
        int count = this.labels.size();
        int[] entityIds = new int[count];
        List<Object> spawnPackets = new ArrayList<>(count * 2);
        List<Object> updatePackets = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            Label label = this.labels.get(index);
            int entityId = this.ids.get(index);
            entityIds[index] = entityId;
            List<Object> fullValues = new ArrayList<>(12);
            List<Object> dynamicValues = new ArrayList<>(4);
            Object textData = text(label.text);
            int brightness = label.glow ? 15728880 : -1;
            byte sharedFlags = label.glow ? (byte) 0x40 : (byte) 0;

            DisplayData.TextDisplayData.Text.addEntityData(textData, fullValues);
            DisplayData.TextDisplayData.Scale.addEntityData(new Vector3f(0.72f), fullValues);
            DisplayData.TextDisplayData.BackgroundColor.addEntityData(0, fullValues);
            DisplayData.TextDisplayData.LineWidth.addEntityData(4096, fullValues);
            DisplayData.TextDisplayData.Flags.addEntityData((byte) 0, fullValues);
            DisplayData.TextDisplayData.TextOpacity.addEntityData((byte) -1, fullValues);
            DisplayData.TextDisplayData.BrightnessOverride.addEntityData(brightness, fullValues);
            DisplayData.TextDisplayData.SharedFlags.addEntityData(sharedFlags, fullValues);
            DisplayData.TextDisplayData.GlowColorOverride.addEntityData(0, fullValues);
            DisplayData.TextDisplayData.Width.addEntityData(DISPLAY_WIDTH, fullValues);
            DisplayData.TextDisplayData.Height.addEntityData(DISPLAY_HEIGHT, fullValues);
            DisplayData.TextDisplayData.ViewRange.addEntityData(DEFAULT_VIEW_RANGE, fullValues);

            DisplayData.TextDisplayData.Text.addEntityData(textData, dynamicValues);
            DisplayData.TextDisplayData.BrightnessOverride.addEntityData(brightness, dynamicValues);
            DisplayData.TextDisplayData.SharedFlags.addEntityData(sharedFlags, dynamicValues);
            DisplayData.TextDisplayData.GlowColorOverride.addEntityData(0, dynamicValues);

            spawnPackets.add(ClientboundAddEntityPacketProxy.INSTANCE.newInstance(
                    entityId,
                    this.uuids.get(index),
                    this.pos.x() + 0.5 + label.x,
                    this.pos.y() + 0.5 + label.y,
                    this.pos.z() + 0.5 + label.z,
                    0,
                    label.yaw,
                    EntityTypesProxy.TEXT_DISPLAY,
                    0,
                    Vec3Proxy.ZERO,
                    0));
            spawnPackets.add(ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(entityId, fullValues));
            updatePackets.add(ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(entityId, dynamicValues));
        }
        this.frame = new Frame(this.labels, entityIds, List.copyOf(spawnPackets), List.copyOf(updatePackets));
        reconcile();
    }

    private void remove(Player player) {
        Object packet = this.remove;
        if (packet != null) {
            PacketTransport.send(player, packet);
        }
    }

    private void sendViewRange(Player player, Frame value, boolean culled) {
        if (value == null || value.entityIds.length == 0) {
            return;
        }
        float range = culled ? 0.0f : (float) (DEFAULT_VIEW_RANGE * player.displayEntityViewDistance());
        List<Object> packets = new ArrayList<>(value.entityIds.length);
        for (int entityId : value.entityIds) {
            List<Object> values = new ArrayList<>(1);
            DisplayData.ViewRange.addEntityData(range, values, true);
            packets.add(ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(entityId, values));
        }
        PacketTransport.sendAll(player, packets);
    }

    private void sendFull(Player player, Frame value, boolean culled) {
        if (!this.active || !this.plugin.isEnabled()) {
            return;
        }
        remove(player);
        PacketTransport.sendAll(player, value.spawnPackets);
        if (culled) {
            sendViewRange(player, value, true);
        }
    }

    private Viewer current(Viewer viewer) {
        Frame value = this.frame;
        if (viewer.sent == value) {
            return viewer;
        }
        if (value == null) {
            remove(viewer.player);
        } else if (viewer.sent != null && viewer.sent.sameLayout(value)) {
            if (this.active && this.plugin.isEnabled()) {
                PacketTransport.sendAll(viewer.player, value.updatePackets);
            }
        } else {
            sendFull(viewer.player, value, viewer.culled);
        }
        return new Viewer(viewer.player, value, viewer.culled);
    }

    private void reconcile() {
        this.viewers.forEach((key, ignored) -> this.viewers.computeIfPresent(key, (id, viewer) -> current(viewer)));
    }

    @Override
    public void setCulled(Player player, boolean culled) {
        this.viewers.computeIfPresent(player.uuid(), (key, viewer) -> {
            if (viewer.player != player || viewer.culled == culled) {
                return viewer;
            }
            if (this.active && this.plugin.isEnabled() && viewer.sent != null) {
                sendViewRange(player, viewer.sent, culled);
            }
            return new Viewer(player, viewer.sent, culled);
        });
    }

    @Override
    public synchronized void show(Player player) {
        if (!this.active || !this.plugin.isEnabled()) {
            return;
        }
        this.viewers.compute(player.uuid(), (key, previous) -> {
            Frame value = this.frame;
            boolean culled = previous != null && previous.culled;
            BY_PLAYER.computeIfAbsent(key, id -> ConcurrentHashMap.newKeySet()).add(this);
            if (value != null) {
                sendFull(player, value, culled);
            }
            return new Viewer(player, value, culled);
        });
    }

    @Override
    public void update(Player player) {
        this.viewers.computeIfPresent(player.uuid(), (key, viewer) -> viewer.player != player ? viewer : current(viewer));
    }

    private void forget(UUID id) {
        BY_PLAYER.computeIfPresent(id, (key, values) -> {
            values.remove(this);
            return values.isEmpty() ? null : values;
        });
    }

    @Override
    public void hide(Player player) {
        this.viewers.computeIfPresent(player.uuid(), (key, viewer) -> {
            if (viewer.player != player) {
                return viewer;
            }
            remove(player);
            forget(key);
            return null;
        });
    }

    @Override
    public void activate() {
        this.active = this.plugin.isEnabled();
        if (this.active) {
            BY_OWNER.computeIfAbsent(this.plugin, key -> ConcurrentHashMap.newKeySet()).add(this);
        }
    }

    @Override
    public synchronized void deactivate() {
        this.active = false;
        this.viewers.forEach((key, viewer) -> {
            remove(viewer.player);
            forget(key);
        });
        this.viewers.clear();
        BY_OWNER.computeIfPresent(this.plugin, (key, values) -> {
            values.remove(this);
            return values.isEmpty() ? null : values;
        });
    }

    public static void quit(org.bukkit.entity.Player actor) {
        Set<BannerTextDisplay> values = BY_PLAYER.get(actor.getUniqueId());
        if (values != null) {
            for (BannerTextDisplay display : new ArrayList<>(values)) {
                display.viewers.computeIfPresent(actor.getUniqueId(), (key, viewer) -> {
                    if (viewer.player.platformPlayer() != actor) {
                        return viewer;
                    }
                    display.forget(key);
                    return null;
                });
            }
        }
    }

    public static void close(Plugin plugin) {
        Set<BannerTextDisplay> values = BY_OWNER.remove(plugin);
        if (values != null) {
            new ArrayList<>(values).forEach(BannerTextDisplay::deactivate);
        }
    }
}
