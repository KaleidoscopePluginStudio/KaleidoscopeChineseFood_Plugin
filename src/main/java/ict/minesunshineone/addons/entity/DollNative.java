package ict.minesunshineone.addons.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

/** Direct native movement/damage calls; reflection is retained only for protected Entity hooks. */
final class DollNative {
    private static final MethodHandle GROUND_POS;
    private static final MethodHandle FLUID;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Method ground = Entity.class.getDeclaredMethod("getOnPos", float.class);
            ground.setAccessible(true);
            GROUND_POS = lookup.unreflect(ground);
            Method fluid = Entity.class.getDeclaredMethod("updateFluidInteraction");
            fluid.setAccessible(true);
            FLUID = lookup.unreflect(fluid);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    static Object raw(org.bukkit.entity.Entity entity) {
        return CraftEntityProxy.INSTANCE.getEntity(entity);
    }

    static void prepare(Object raw) {
        ((Entity) raw).noPhysics = false;
    }

    static void base(Object raw) {
        ((Entity) raw).baseTick();
    }

    static void move(Object raw) {
        Entity entity = (Entity) raw;
        entity.move(MoverType.SELF, entity.getDeltaMovement());
    }

    static void velocity(Object raw, Vector value) {
        ((Entity) raw).setDeltaMovement(value.getX(), value.getY(), value.getZ());
    }

    static float friction(org.bukkit.entity.Entity entity, Object raw) {
        try {
            BlockPos pos = (BlockPos) GROUND_POS.invoke((Entity) raw, 0.999999f);
            BlockState state = ((Level) BukkitAdaptor.adapt(entity.getWorld()).minecraftWorld()).getBlockStateIfLoaded(pos);
            return state == null ? 0.6f : state.getBlock().getFriction();
        } catch (Throwable error) {
            throw failure(error);
        }
    }

    static void fluid(Object raw) {
        try {
            FLUID.invoke((Entity) raw);
        } catch (Throwable error) {
            throw failure(error);
        }
    }

    static void impulse(Object raw) {
        ((Entity) raw).needsSync = true;
    }

    static boolean free(org.bukkit.entity.Entity entity, Object raw) {
        return ((Level) BukkitAdaptor.adapt(entity.getWorld()).minecraftWorld()).noCollision((Entity) raw);
    }

    static boolean pickable(org.bukkit.entity.Entity entity) {
        return ((Entity) raw(entity)).isPickable();
    }

    static boolean invulnerable(Object raw, Object source) {
        return ((Entity) raw).isInvulnerableToBase((DamageSource) source);
    }

    static EntityDamageEvent damage(Object raw, Object source, double amount) {
        return CraftEventFactory.callNonLivingEntityDamageEvent((Entity) raw, (DamageSource) source, amount, false);
    }

    static boolean mayPlace(org.bukkit.entity.Player player, Block block, BlockFace face, org.bukkit.inventory.ItemStack stack) {
        return ((Player) raw(player)).mayUseItemAt(
                new BlockPos(block.getX(), block.getY(), block.getZ()),
                Direction.valueOf(face.name()),
                (ItemStack) ItemStackUtils.wrap(stack).minecraftItem()
        );
    }

    private static IllegalStateException failure(Throwable error) {
        return new IllegalStateException("Native entity-doll API failed", error);
    }
}
