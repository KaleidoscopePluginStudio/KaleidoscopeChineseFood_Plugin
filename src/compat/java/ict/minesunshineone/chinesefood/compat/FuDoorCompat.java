package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** Direct NMS door/trapdoor access for Fu backing decorations. */
final class FuDoorCompat implements CompatBridge.FuDoorService {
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
            throw new ExceptionInInitializerError(error);
        }
    }

    @Override
    public int nativeKind(Object block) {
        return block instanceof DoorBlock ? 1 : (block instanceof TrapDoorBlock ? 2 : 0);
    }

    @Override
    public boolean nativeHandOpenable(Object block) {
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

    @Override
    public void toggleNative(Object block, Object state, Object level, Object pos, Object player, boolean open) {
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
