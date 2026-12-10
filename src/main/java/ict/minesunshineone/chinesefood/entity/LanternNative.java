package ict.minesunshineone.chinesefood.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import org.bukkit.Location;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.ThreadLocalRandom;

/** Direct native movement retains collision and avoids Bukkit's forced velocity packets. */
public final class LanternNative {
    private static final EntityDimensions SIZE = EntityDimensions.fixed(0.5f, 1.0f);
    private static final MethodHandle DIMENSIONS;
    private static final MethodHandle BOX;

    static {
        try {
            MethodHandles.Lookup privateEntity = MethodHandles.privateLookupIn(Entity.class, MethodHandles.lookup());
            DIMENSIONS = privateEntity.findSetter(Entity.class, "dimensions", EntityDimensions.class);
            BOX = privateEntity.findVirtual(Entity.class, "makeBoundingBox", MethodType.methodType(AABB.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private LanternNative() { }

    public static void bind() { }

    public static void geometry(Object raw) {
        try {
            Entity entity = (Entity) raw;
            DIMENSIONS.invokeExact(entity, SIZE);
            entity.noPhysics = false;
            entity.blocksBuilding = true;
            entity.setBoundingBox((AABB) BOX.invokeExact(entity));
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot apply lantern dimensions", error);
        }
    }

    public static void velocity(Object raw, double x, double y, double z) {
        ((Entity) raw).setDeltaMovement(x, y, z);
    }

    public static void move(Object raw, double riseSpeed) {
        Entity entity = (Entity) raw;
        Vec3 velocity = entity.getDeltaMovement();
        double x = velocity.x;
        double y = LanternMotion.accelerate(velocity.y, riseSpeed);
        double z = velocity.z;
        entity.setDeltaMovement(x, y, z);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        velocity = entity.getDeltaMovement();
        x = velocity.x;
        y = velocity.y;
        z = velocity.z;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextFloat() < 0.05f) {
            x += (random.nextFloat() - 0.5f) * 0.02;
            z += (random.nextFloat() - 0.5f) * 0.02;
        }
        entity.setDeltaMovement(x * 0.95, y * 0.98, z * 0.95);
    }

    public static boolean remove(Location at) {
        Level level = (Level) BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        return level.removeBlock(new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), false);
    }

    public static void launchSound(Location at) {
        Level level = (Level) BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        level.levelEvent(1009, new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), 0);
    }

    public static Location source(Object rawSource) {
        BlockSource source = (BlockSource) rawSource;
        BlockPos pos = source.pos();
        return new Location(source.level().getWorld(), pos.getX(), pos.getY(), pos.getZ());
    }

    public static Object blockEntity(Location at) {
        Level level = (Level) BukkitAdaptor.adapt(at.getWorld()).minecraftWorld();
        return level.getBlockEntity(new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()));
    }

    public static Object sourceItem(Object rawSource, int slot) {
        return ((BlockSource) rawSource).blockEntity().getItem(slot);
    }

    public static boolean sourceOwns(Object rawSource, Object stack, int slot) {
        BlockSource source = (BlockSource) rawSource;
        return source.blockEntity() == source.level().getBlockEntity(source.pos())
                && source.blockEntity().getItem(slot) == stack;
    }

    public static int sourceSlot(Object source, Object stack) {
        for (int slot = 0; slot < 9; slot++) {
            if (sourceOwns(source, stack, slot)) {
                return slot;
            }
        }
        return -1;
    }

    public static void consume(Object raw) {
        ((ItemStack) raw).shrink(1);
    }
}
