package ict.minesunshineone.chinesefood.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.momirealms.craftengine.bukkit.block.behavior.DoorBlockBehavior;
import net.momirealms.craftengine.bukkit.block.behavior.TrapDoorBlockBehavior;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.property.type.DoorHinge;
import net.momirealms.craftengine.core.block.property.type.SingleBlockHalf;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.UseOnContext;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

/** Native toggles keep vanilla sounds, door halves, redstone and game events. */
public final class FuDoorAccess {
    private static final MethodHandle TRAP_TYPE;
    private static final MethodHandle TOGGLE_TRAP;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Method trapType = TrapDoorBlock.class.getDeclaredMethod("getType");
            trapType.setAccessible(true);
            TRAP_TYPE = lookup.unreflect(trapType);
            Method toggle = TrapDoorBlock.class.getDeclaredMethod("toggle", BlockState.class, Level.class, BlockPos.class, Player.class);
            toggle.setAccessible(true);
            TOGGLE_TRAP = lookup.unreflect(toggle);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native Fu door API changed", error);
        }
    }

    private FuDoorAccess() { }

    private static int nativeKind(Object block) {
        return block instanceof DoorBlock ? 1 : (block instanceof TrapDoorBlock ? 2 : 0);
    }

    public static int kind(Object state) {
        var custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            if (custom.behavior().getFirst(DoorBlockBehavior.class) != null) return 1;
            if (custom.behavior().getFirst(TrapDoorBlockBehavior.class) != null) return 2;
            return 0;
        }
        return nativeKind(BlockStateUtils.getBlockOwner(state));
    }

    public static String model(Direction facing, Object state) {
        var custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            var door = custom.behavior().getFirst(DoorBlockBehavior.class);
            if (door != null) return FuRules.door(facing, custom.get(door.facingProperty), custom.get(door.openProperty), custom.get(door.hingeProperty) == DoorHinge.LEFT);
            var trap = custom.behavior().getFirst(TrapDoorBlockBehavior.class);
            if (trap != null) return FuRules.trap(facing, custom.get(trap.facingProperty), custom.get(trap.openProperty), custom.get(trap.halfProperty) == SingleBlockHalf.BOTTOM);
            return "normal";
        }
        return FuRules.model(facing, BlockStateUtils.fromBlockData(state), nativeKind(BlockStateUtils.getBlockOwner(state)));
    }

    public static boolean handOpenable(Object state) {
        var custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            var door = custom.behavior().getFirst(DoorBlockBehavior.class);
            if (door != null) return door.canOpenWithHand;
            var trap = custom.behavior().getFirst(TrapDoorBlockBehavior.class);
            return trap != null && trap.canOpenWithHand;
        }
        Object block = BlockStateUtils.getBlockOwner(state);
        if (block instanceof DoorBlock door) {
            return door.type().canOpenByHand();
        }
        if (block instanceof TrapDoorBlock trap) {
            try {
                return ((BlockSetType) TRAP_TYPE.invokeExact(trap)).canOpenByHand();
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot read Fu door type", error);
            }
        }
        return false;
    }

    public static InteractionResult toggle(UseOnContext context, Object state) {
        var custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            var door = custom.behavior().getFirst(DoorBlockBehavior.class);
            if (door != null) return door.useWithoutItem(context, custom);
            var trap = custom.behavior().getFirst(TrapDoorBlockBehavior.class);
            return trap == null ? InteractionResult.PASS : trap.useWithoutItem(context, custom);
        }
        toggle(BlockStateUtils.getBlockOwner(state), state, context.getLevel().minecraftWorld(),
                LocationUtils.toBlockPos(context.getClickedPos()), context.getPlayer().minecraftPlayer(),
                !((org.bukkit.block.data.Openable) BlockStateUtils.fromBlockData(state)).isOpen());
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    public static void toggle(Object block, Object state, Object level, Object pos, Object player, boolean open) {
        if (block instanceof DoorBlock door) {
            door.setOpen((Entity) player, (Level) level, (BlockState) state, (BlockPos) pos, open);
            return;
        }
        try {
            TOGGLE_TRAP.invokeExact((TrapDoorBlock) block, (BlockState) state, (Level) level, (BlockPos) pos, (Player) player);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot toggle Fu backing door", error);
        }
    }
}
