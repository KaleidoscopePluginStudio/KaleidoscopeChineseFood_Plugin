package ict.minesunshineone.chinesefood.compat;

import java.lang.reflect.Method;
import net.momirealms.craftengine.proxy.minecraft.core.DirectionProxy;
import net.momirealms.craftengine.proxy.minecraft.world.ContainerProxy;
import org.bukkit.inventory.Inventory;

/** HopperBlockEntity container and sided extraction helper. */
final class BowlContainerCompat implements CompatBridge.BowlContainerService {
    private final Method blockContainer;
    private final Method canTake;
    private final Method inventory;

    BowlContainerCompat() {
        try {
            Class<?> hopper = Class.forName("net.minecraft.world.level.block.entity.HopperBlockEntity");
            this.blockContainer = hopper.getDeclaredMethod("getBlockContainer",
                    Class.forName("net.minecraft.world.level.Level"),
                    Class.forName("net.minecraft.core.BlockPos"),
                    Class.forName("net.minecraft.world.level.block.state.BlockState"));
            this.canTake = hopper.getDeclaredMethod("canTakeItemFromContainer",
                    ContainerProxy.CLASS,
                    ContainerProxy.CLASS,
                    Class.forName("net.minecraft.world.item.ItemStack"),
                    int.class,
                    DirectionProxy.CLASS);
            this.inventory = hopper.getDeclaredMethod("getInventory", ContainerProxy.CLASS);
            if (!this.blockContainer.trySetAccessible() || !this.canTake.trySetAccessible() || !this.inventory.trySetAccessible()) {
                throw new IllegalStateException("Native bowl container methods are inaccessible");
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native bowl container signatures changed", error);
        }
    }

    @Override
    public Object blockContainer(Object level, Object pos, Object state) {
        try {
            return this.blockContainer.invoke(null, level, pos, state);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot access bowl source container", error);
        }
    }

    @Override
    public Inventory inventory(Object container) {
        try {
            return (Inventory) this.inventory.invoke(null, container);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot expose bowl source inventory", error);
        }
    }

    @Override
    public boolean canTake(Object destination, Object source, Object item, int slot) {
        try {
            return (boolean) this.canTake.invoke(null, destination, source, item, slot, DirectionProxy.UP);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot check sided bowl extraction", error);
        }
    }
}
