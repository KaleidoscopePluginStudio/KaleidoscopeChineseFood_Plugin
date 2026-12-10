package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import java.util.stream.IntStream;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.bukkit.world.BukkitWorld;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.proxy.minecraft.core.DirectionProxy;
import net.momirealms.craftengine.proxy.minecraft.world.ContainerProxy;
import net.momirealms.craftengine.proxy.minecraft.world.WorldlyContainerProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.inventory.Inventory;

/** Uses the native block container and sided extraction rules; never searches inventory entities. */
public final class BowlContainers {
    private final CompatBridge.BowlContainerService nativeContainers;

    public BowlContainers() {
        this.nativeContainers = CompatBridge.get().bowlContainers();
    }

    public record Source(Object container, Object state, Object nativeEntity, Object customEntity, Location position,
                         Location partner, Object partnerEntity, Object partnerState) { }

    public record Lookup(Source source, boolean retry) { }

    public Lookup below(CEWorld storage, BlockPos rack) {
        World world = (World) storage.world().platformWorld();
        Location position = new Location(world, rack.x(), rack.y() - 1, rack.z());
        if (position.getBlockY() < world.getMinHeight()) {
            return new Lookup(null, false);
        }
        if (!owned(position)) {
            return new Lookup(null, true);
        }
        Block block = position.getBlock();
        if (block.getType() == Material.HOPPER) {
            return new Lookup(null, false);
        }
        Object level = storage.world().minecraftWorld();
        Object pos = LocationUtils.toBlockPos(rack.offset(0, -1, 0));
        Object nativeEntity = BlockGetterProxy.INSTANCE.getBlockEntity(level, pos);
        Object customEntity = storage.getBlockEntityAtIfLoaded(rack.offset(0, -1, 0));
        if (nativeEntity == null && customEntity == null) {
            return new Lookup(null, false);
        }
        Location partner = null;
        Object partnerEntity = null;
        Object partnerState = null;
        if (block.getBlockData() instanceof Chest chest && chest.getType() != Chest.Type.SINGLE) {
            BlockFace face = switch (chest.getFacing()) {
                case NORTH -> BlockFace.EAST;
                case EAST -> BlockFace.SOUTH;
                case SOUTH -> BlockFace.WEST;
                default -> BlockFace.NORTH;
            };
            if (chest.getType() == Chest.Type.RIGHT) {
                face = face.getOppositeFace();
            }
            partner = position.clone().add(face.getModX(), 0, face.getModZ());
            if (!owned(partner)) {
                return new Lookup(null, true);
            }
            Object otherPos = LocationUtils.toBlockPos(new BlockPos(partner.getBlockX(), partner.getBlockY(), partner.getBlockZ()));
            partnerEntity = BlockGetterProxy.INSTANCE.getBlockEntity(level, otherPos);
            partnerState = BlockGetterProxy.INSTANCE.getBlockState(level, otherPos);
        }
        Object state = BlockGetterProxy.INSTANCE.getBlockState(level, pos);
        Object container = this.nativeContainers.blockContainer(level, pos, state);
        return new Lookup(container == null ? null : new Source(container, state, nativeEntity, customEntity,
                position, partner, partnerEntity, partnerState), false);
    }

    public boolean valid(Source source) {
        if (!owned(source.position()) || (source.partner() != null && !owned(source.partner()))) {
            return false;
        }
        BukkitWorld world = BukkitAdaptor.adapt(source.position().getWorld());
        Object level = world.minecraftWorld();
        Location location = source.position();
        BlockPos pos = new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        Object raw = LocationUtils.toBlockPos(pos);
        if (BlockGetterProxy.INSTANCE.getBlockState(level, raw) != source.state()
                || BlockGetterProxy.INSTANCE.getBlockEntity(level, raw) != source.nativeEntity()
                || world.storageWorld().getBlockEntityAtIfLoaded(pos) != source.customEntity()) {
            return false;
        }
        if (source.partner() != null) {
            Location partner = source.partner();
            Object otherPos = LocationUtils.toBlockPos(new BlockPos(partner.getBlockX(), partner.getBlockY(), partner.getBlockZ()));
            if (BlockGetterProxy.INSTANCE.getBlockEntity(level, otherPos) != source.partnerEntity()
                    || BlockGetterProxy.INSTANCE.getBlockState(level, otherPos) != source.partnerState()) {
                return false;
            }
        }
        return true;
    }

    private static boolean owned(Location location) {
        return location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && Bukkit.isOwnedByCurrentRegion(location);
    }

    public int[] slots(Object source) {
        return WorldlyContainerProxy.CLASS.isInstance(source)
                ? WorldlyContainerProxy.INSTANCE.getSlotsForFace(source, DirectionProxy.UP)
                : IntStream.range(0, ContainerProxy.INSTANCE.getContainerSize(source)).toArray();
    }

    public Inventory inventory(Object source) {
        return this.nativeContainers.inventory(source);
    }

    public boolean canTake(Object destination, Object source, Object item, int slot) {
        return this.nativeContainers.canTake(destination, source, item, slot);
    }
}
