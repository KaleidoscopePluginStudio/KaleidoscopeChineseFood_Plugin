package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.entity.BowlStackController;
import ict.minesunshineone.chinesefood.block.entity.BowlStackView;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.block.behavior.WaterloggedBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.*;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;

public final class BowlStackBehavior extends WaterloggedBlockBehavior implements EntityBlock, WorldlyContainerHolder {
    private final KaleidoscopeChineseFoodPlugin plugin;
    @SuppressWarnings("unchecked")
    public BowlStackBehavior(BlockDefinition definition, KaleidoscopeChineseFoodPlugin plugin) { super(definition, (Property<Boolean>) definition.getProperty("waterlogged")); this.plugin = plugin; }
    @Override public void initControllerId(int id) { }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) { return new BowlStackController(entity, plugin); }
    public static BowlStackController controller(Location location) {
        if (!Bukkit.isOwnedByCurrentRegion(location)) return null;
        var entity = BukkitAdaptor.adapt(location.getWorld()).storageWorld().getBlockEntityAtIfLoaded(new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ()));
        return entity == null ? null : entity.controller.get(BowlStackController.class, 0);
    }
    private Location location(Object level, Object rawPos) {
        var pos = LocationUtils.fromBlockPos(rawPos); return new Location(LevelProxy.INSTANCE.getWorld(level), pos.x(), pos.y(), pos.z());
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        var placed = super.updateStateForPlacement(context, state)
                .with(state.<Direction>getProperty("facing"), context.getHorizontalDirection().opposite())
                .with(state.<Boolean>getProperty("is_wooden"), false);
        return BowlStackView.withInventoryCount(placed, 0);
    }
    @Override public Object updateShape(Object block, Object[] args) {
        Object result = super.updateShape(block, args);
        if (DirectionUtils.fromNMSDirection(args[updateShape$direction]) == Direction.DOWN) {
            var controller = controller(location(args[updateShape$level], args[updateShape$blockPos])); if (controller != null) controller.belowChanged();
        }
        return result;
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context, ImmutableBlockState state) { return true; }
    @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!plugin.isEnabled() || context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        Player player = (Player) context.getPlayer().platformPlayer(); var pos = context.getClickedPos();
        Location location = new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(location) || player.getGameMode() == GameMode.SPECTATOR
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, location)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.OPEN_CONTAINER, location)) return InteractionResult.FAIL;
        var controller = controller(location);
        return controller != null && controller.interact(player) ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.PASS;
    }
    @Override public Object getContainer(Object block, Object[] args) {
        var controller = controller(location(args[1], args[2])); return controller == null ? null : controller.container();
    }
    @Override public boolean hasAnalogOutputSignal(Object block, Object[] args) { return true; }
    @Override public int getAnalogOutputSignal(Object block, Object[] args) {
        var controller = controller(location(args[1], args[2])); return controller == null ? 0 : controller.signal();
    }
}
