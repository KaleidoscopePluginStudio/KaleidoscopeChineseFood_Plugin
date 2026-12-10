package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import net.momirealms.craftengine.bukkit.block.behavior.DoorBlockBehavior;
import net.momirealms.craftengine.bukkit.block.behavior.TrapDoorBlockBehavior;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.property.type.DoorHinge;
import net.momirealms.craftengine.core.block.property.type.SingleBlockHalf;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import org.bukkit.block.data.Openable;

/** Native toggles keep vanilla sounds, door halves, redstone and game events. */
public final class FuDoorAccess {
    private FuDoorAccess() { }

    private static int nativeKind(Object block) {
        return CompatBridge.get().fuDoor().nativeKind(block);
    }

    public static int kind(Object state) {
        ImmutableBlockState custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            if (custom.behavior().getFirst(DoorBlockBehavior.class) != null) {
                return 1;
            }
            if (custom.behavior().getFirst(TrapDoorBlockBehavior.class) != null) {
                return 2;
            }
            return 0;
        }
        return nativeKind(BlockStateUtils.getBlockOwner(state));
    }

    public static String model(Direction facing, Object state) {
        ImmutableBlockState custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            DoorBlockBehavior door = custom.behavior().getFirst(DoorBlockBehavior.class);
            if (door != null) {
                return FuRules.door(facing, custom.get(door.facingProperty), custom.get(door.openProperty),
                        custom.get(door.hingeProperty) == DoorHinge.LEFT);
            }
            TrapDoorBlockBehavior trap = custom.behavior().getFirst(TrapDoorBlockBehavior.class);
            if (trap != null) {
                return FuRules.trap(facing, custom.get(trap.facingProperty), custom.get(trap.openProperty),
                        custom.get(trap.halfProperty) == SingleBlockHalf.BOTTOM);
            }
            return "normal";
        }
        return FuRules.model(facing, BlockStateUtils.fromBlockData(state), nativeKind(BlockStateUtils.getBlockOwner(state)));
    }

    public static boolean handOpenable(Object state) {
        ImmutableBlockState custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            DoorBlockBehavior door = custom.behavior().getFirst(DoorBlockBehavior.class);
            if (door != null) {
                return door.canOpenWithHand;
            }
            TrapDoorBlockBehavior trap = custom.behavior().getFirst(TrapDoorBlockBehavior.class);
            return trap != null && trap.canOpenWithHand;
        }
        return CompatBridge.get().fuDoor().nativeHandOpenable(BlockStateUtils.getBlockOwner(state));
    }

    public static InteractionResult toggle(UseOnContext context, Object state) {
        ImmutableBlockState custom = BlockStateUtils.getNullableCustomBlockState(state);
        if (custom != null) {
            DoorBlockBehavior door = custom.behavior().getFirst(DoorBlockBehavior.class);
            if (door != null) {
                return door.useWithoutItem(context, custom);
            }
            TrapDoorBlockBehavior trap = custom.behavior().getFirst(TrapDoorBlockBehavior.class);
            return trap == null ? InteractionResult.PASS : trap.useWithoutItem(context, custom);
        }
        CompatBridge.get().fuDoor().toggleNative(
                BlockStateUtils.getBlockOwner(state),
                state,
                context.getLevel().minecraftWorld(),
                LocationUtils.toBlockPos(context.getClickedPos()),
                context.getPlayer().minecraftPlayer(),
                !((Openable) BlockStateUtils.fromBlockData(state)).isOpen());
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
