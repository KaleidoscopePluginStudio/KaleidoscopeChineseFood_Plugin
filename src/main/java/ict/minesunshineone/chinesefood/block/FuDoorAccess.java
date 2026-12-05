package ict.minesunshineone.chinesefood.block;

import java.lang.invoke.*;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.bukkit.block.behavior.DoorBlockBehavior;
import net.momirealms.craftengine.bukkit.block.behavior.TrapDoorBlockBehavior;
import net.momirealms.craftengine.core.block.property.type.DoorHinge;
import net.momirealms.craftengine.core.block.property.type.SingleBlockHalf;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.UseOnContext;

/** Native toggles keep vanilla sounds, door halves, redstone and game events. Resolve once, invoke only on clicks. */
public final class FuDoorAccess {
    private static final Class<?> DOOR,TRAP;
    private static final MethodHandle DOOR_TYPE,TRAP_TYPE,CAN_OPEN,OPEN_DOOR,TOGGLE_TRAP;
    static{try{
        DOOR=Class.forName("net.minecraft.world.level.block.DoorBlock");TRAP=Class.forName("net.minecraft.world.level.block.TrapDoorBlock");
        Class<?> type=Class.forName("net.minecraft.world.level.block.state.properties.BlockSetType"),level=Class.forName("net.minecraft.world.level.Level"),
            state=Class.forName("net.minecraft.world.level.block.state.BlockState"),pos=Class.forName("net.minecraft.core.BlockPos"),player=Class.forName("net.minecraft.world.entity.player.Player");
        var lookup=MethodHandles.lookup();DOOR_TYPE=lookup.unreflect(DOOR.getMethod("type")).asType(MethodType.methodType(Object.class,Object.class));
        var trapType=TRAP.getDeclaredMethod("getType");trapType.setAccessible(true);TRAP_TYPE=lookup.unreflect(trapType).asType(MethodType.methodType(Object.class,Object.class));
        CAN_OPEN=lookup.unreflect(type.getMethod("canOpenByHand")).asType(MethodType.methodType(boolean.class,Object.class));
        OPEN_DOOR=lookup.unreflect(DOOR.getMethod("setOpen",Class.forName("net.minecraft.world.entity.Entity"),level,state,pos,boolean.class))
            .asType(MethodType.methodType(void.class,Object.class,Object.class,Object.class,Object.class,Object.class,boolean.class));
        var toggle=TRAP.getDeclaredMethod("toggle",state,level,pos,player);toggle.setAccessible(true);TOGGLE_TRAP=lookup.unreflect(toggle)
            .asType(MethodType.methodType(void.class,Object.class,Object.class,Object.class,Object.class,Object.class));
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Native Fu door API changed",error);}}
    private FuDoorAccess(){}
    private static int nativeKind(Object block){return DOOR.isInstance(block)?1:TRAP.isInstance(block)?2:0;}
    public static int kind(Object state){var custom=BlockStateUtils.getNullableCustomBlockState(state);if(custom!=null){if(custom.behavior().getFirst(DoorBlockBehavior.class)!=null)return 1;if(custom.behavior().getFirst(TrapDoorBlockBehavior.class)!=null)return 2;return 0;}return nativeKind(BlockStateUtils.getBlockOwner(state));}
    public static String model(Direction facing,Object state){
        var custom=BlockStateUtils.getNullableCustomBlockState(state);
        if(custom!=null){var door=custom.behavior().getFirst(DoorBlockBehavior.class);if(door!=null)return FuRules.door(facing,custom.get(door.facingProperty),custom.get(door.openProperty),custom.get(door.hingeProperty)==DoorHinge.LEFT);
            var trap=custom.behavior().getFirst(TrapDoorBlockBehavior.class);if(trap!=null)return FuRules.trap(facing,custom.get(trap.facingProperty),custom.get(trap.openProperty),custom.get(trap.halfProperty)==SingleBlockHalf.BOTTOM);return "normal";}
        return FuRules.model(facing,BlockStateUtils.fromBlockData(state),nativeKind(BlockStateUtils.getBlockOwner(state)));
    }
    public static boolean handOpenable(Object state){
        var custom=BlockStateUtils.getNullableCustomBlockState(state);if(custom!=null){var door=custom.behavior().getFirst(DoorBlockBehavior.class);if(door!=null)return door.canOpenWithHand;var trap=custom.behavior().getFirst(TrapDoorBlockBehavior.class);return trap!=null&&trap.canOpenWithHand;}
        Object block=BlockStateUtils.getBlockOwner(state);try{
        Object type;if(DOOR.isInstance(block))type=DOOR_TYPE.invokeExact(block);else if(TRAP.isInstance(block))type=TRAP_TYPE.invokeExact(block);else return false;
        return (boolean)CAN_OPEN.invokeExact(type);
    }catch(Throwable error){throw new IllegalStateException("Cannot read Fu door type",error);}}
    public static InteractionResult toggle(UseOnContext context,Object state){
        var custom=BlockStateUtils.getNullableCustomBlockState(state);if(custom!=null){var door=custom.behavior().getFirst(DoorBlockBehavior.class);if(door!=null)return door.useWithoutItem(context,custom);var trap=custom.behavior().getFirst(TrapDoorBlockBehavior.class);return trap==null?InteractionResult.PASS:trap.useWithoutItem(context,custom);}
        toggle(BlockStateUtils.getBlockOwner(state),state,context.getLevel().minecraftWorld(),LocationUtils.toBlockPos(context.getClickedPos()),context.getPlayer().minecraftPlayer(),!((org.bukkit.block.data.Openable)BlockStateUtils.fromBlockData(state)).isOpen());return InteractionResult.SUCCESS_AND_CANCEL;
    }
    public static void toggle(Object block,Object state,Object level,Object pos,Object player,boolean open){try{
        if(DOOR.isInstance(block))OPEN_DOOR.invokeExact(block,player,level,state,pos,open);else TOGGLE_TRAP.invokeExact(block,state,level,pos,player);
    }catch(Throwable error){throw new IllegalStateException("Cannot toggle Fu backing door",error);}}
}
