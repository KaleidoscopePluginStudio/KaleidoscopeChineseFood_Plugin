package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.entity.PickleJarController;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.block.behavior.WaterloggedBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.*;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;

public final class PickleJarBehavior extends WaterloggedBlockBehavior implements EntityBlock, WorldlyContainerHolder {
    private final KaleidoscopeChineseFoodPlugin plugin;
    @SuppressWarnings("unchecked")
    public PickleJarBehavior(BlockDefinition definition, KaleidoscopeChineseFoodPlugin plugin) { super(definition, (Property<Boolean>) definition.getProperty("waterlogged")); this.plugin = plugin; }
    @Override public void initControllerId(int id) { }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) { return new PickleJarController(entity, plugin); }
    public static PickleJarController controller(Location location) {
        if (!Bukkit.isOwnedByCurrentRegion(location)) return null;
        var entity = BukkitAdaptor.adapt(location.getWorld()).storageWorld().getBlockEntityAtIfLoaded(new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ()));
        return entity == null ? null : entity.controller.get(PickleJarController.class, 0);
    }
    private PickleJarController controller(org.bukkit.World world, BlockPos pos) {
        if (!Bukkit.isOwnedByCurrentRegion(new Location(world, pos.x(), pos.y(), pos.z()))) return null;
        var entity = BukkitAdaptor.adapt(world).storageWorld().getBlockEntityAtIfLoaded(pos);
        return entity == null ? null : entity.controller.get(PickleJarController.class, 0);
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context, ImmutableBlockState state) { return true; }
    @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!plugin.isEnabled() || context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        Player player = (Player) context.getPlayer().platformPlayer();
        var world = (org.bukkit.World) context.getLevel().platformWorld(); var pos = context.getClickedPos();
        Location location = new Location(world, pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(location) || player.getGameMode() == GameMode.SPECTATOR
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, location)) return InteractionResult.FAIL;
        var controller = controller(world, pos);
        return controller != null && controller.interact(player) ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.PASS;
    }
    @Override public Object getContainer(Object block, Object[] args) {
        var controller = controller(LevelProxy.INSTANCE.getWorld(args[1]), LocationUtils.fromBlockPos(args[2]));
        return controller == null ? null : controller.container();
    }
    @Override public boolean hasAnalogOutputSignal(Object block, Object[] args) { return true; }
    @Override public int getAnalogOutputSignal(Object block, Object[] args) {
        var controller = controller(LevelProxy.INSTANCE.getWorld(args[1]), LocationUtils.fromBlockPos(args[2]));
        return controller == null ? 0 : controller.signal();
    }
}
