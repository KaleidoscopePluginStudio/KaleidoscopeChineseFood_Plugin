package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.proxy.minecraft.core.DirectionProxy;
import net.momirealms.craftengine.proxy.minecraft.world.*;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import java.lang.reflect.Method;
import java.util.stream.IntStream;

/** Uses the native block container and sided extraction rules; never searches inventory entities. */
public final class BowlContainers {
    private final Method blockContainer, canTake, inventory;
    public BowlContainers() {
        try {
            Class<?> hopper = Class.forName("net.minecraft.world.level.block.entity.HopperBlockEntity");
            blockContainer = hopper.getDeclaredMethod("getBlockContainer", Class.forName("net.minecraft.world.level.Level"), Class.forName("net.minecraft.core.BlockPos"), Class.forName("net.minecraft.world.level.block.state.BlockState"));
            canTake = hopper.getDeclaredMethod("canTakeItemFromContainer", ContainerProxy.CLASS, ContainerProxy.CLASS, Class.forName("net.minecraft.world.item.ItemStack"), int.class, DirectionProxy.CLASS);
            inventory = hopper.getDeclaredMethod("getInventory", ContainerProxy.CLASS);
            if (!blockContainer.trySetAccessible() || !canTake.trySetAccessible() || !inventory.trySetAccessible()) throw new IllegalStateException("Native bowl container methods are inaccessible");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native bowl container signatures changed", error); }
    }
    public record Source(Object container, Object state, Object nativeEntity, Object customEntity, Location position, Location partner, Object partnerEntity, Object partnerState) { }
    public record Lookup(Source source, boolean retry) { }
    public Lookup below(CEWorld storage, BlockPos rack) {
        World world = (World) storage.world().platformWorld();
        Location position = new Location(world, rack.x(), rack.y() - 1, rack.z());
        if (position.getBlockY() < world.getMinHeight()) return new Lookup(null, false);
        if (!owned(position)) return new Lookup(null, true);
        var block = position.getBlock(); if (block.getType() == Material.HOPPER) return new Lookup(null, false);
        Object level = storage.world().minecraftWorld(), pos = LocationUtils.toBlockPos(rack.offset(0, -1, 0));
        Object nativeEntity = BlockGetterProxy.INSTANCE.getBlockEntity(level, pos);
        Object customEntity = storage.getBlockEntityAtIfLoaded(rack.offset(0, -1, 0));
        if (nativeEntity == null && customEntity == null) return new Lookup(null, false);
        Location partner = null; Object partnerEntity = null, partnerState = null;
        if (block.getBlockData() instanceof Chest chest && chest.getType() != Chest.Type.SINGLE) {
            BlockFace face = switch (chest.getFacing()) { case NORTH -> BlockFace.EAST; case EAST -> BlockFace.SOUTH; case SOUTH -> BlockFace.WEST; default -> BlockFace.NORTH; };
            if (chest.getType() == Chest.Type.RIGHT) face = face.getOppositeFace();
            partner = position.clone().add(face.getModX(), 0, face.getModZ()); if (!owned(partner)) return new Lookup(null, true);
            Object otherPos = LocationUtils.toBlockPos(new BlockPos(partner.getBlockX(), partner.getBlockY(), partner.getBlockZ()));
            partnerEntity = BlockGetterProxy.INSTANCE.getBlockEntity(level, otherPos);
            partnerState = BlockGetterProxy.INSTANCE.getBlockState(level, otherPos);
        }
        Object state = BlockGetterProxy.INSTANCE.getBlockState(level, pos);
        try {
            Object container = blockContainer.invoke(null, level, pos, state);
            return new Lookup(container == null ? null : new Source(container, state, nativeEntity, customEntity, position, partner, partnerEntity, partnerState), false);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot access bowl source container", error); }
    }
    public boolean valid(Source source) {
        if (!owned(source.position()) || source.partner() != null && !owned(source.partner())) return false;
        var world = BukkitAdaptor.adapt(source.position().getWorld());
        Object level = world.minecraftWorld(); var location = source.position();
        BlockPos pos = new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ()); Object raw = LocationUtils.toBlockPos(pos);
        if (BlockGetterProxy.INSTANCE.getBlockState(level, raw) != source.state()
                || BlockGetterProxy.INSTANCE.getBlockEntity(level, raw) != source.nativeEntity()
                || world.storageWorld().getBlockEntityAtIfLoaded(pos) != source.customEntity()) return false;
        if (source.partner() != null) {
            var partner = source.partner();
            Object otherPos = LocationUtils.toBlockPos(new BlockPos(partner.getBlockX(), partner.getBlockY(), partner.getBlockZ()));
            if (BlockGetterProxy.INSTANCE.getBlockEntity(level, otherPos) != source.partnerEntity() || BlockGetterProxy.INSTANCE.getBlockState(level, otherPos) != source.partnerState()) return false;
        }
        return true;
    }
    private static boolean owned(Location location) {
        return location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4) && Bukkit.isOwnedByCurrentRegion(location);
    }
    public int[] slots(Object source) {
        return WorldlyContainerProxy.CLASS.isInstance(source) ? WorldlyContainerProxy.INSTANCE.getSlotsForFace(source, DirectionProxy.UP)
                : IntStream.range(0, ContainerProxy.INSTANCE.getContainerSize(source)).toArray();
    }
    public org.bukkit.inventory.Inventory inventory(Object source) {
        try { return (org.bukkit.inventory.Inventory) inventory.invoke(null, source); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot expose bowl source inventory", error); }
    }
    public boolean canTake(Object destination, Object source, Object item, int slot) {
        try { return (boolean) canTake.invoke(null, destination, source, item, slot, DirectionProxy.UP); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot check sided bowl extraction", error); }
    }
}
