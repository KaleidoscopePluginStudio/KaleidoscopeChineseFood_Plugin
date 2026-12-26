package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.block.entity.FirecrackerController;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.RotationUtils;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

public final class FirecrackerBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final JavaPlugin plugin;
    public FirecrackerBehavior(BlockDefinition block,JavaPlugin plugin){super(block);this.plugin=plugin;}
    @Override public void initControllerId(int id){}
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity){return new FirecrackerController(entity,plugin);}
    @Override public Object rotate(Object block,Object[] args){var state=BlockStateUtils.getNullableCustomBlockState(args[0]);return state==null?args[0]:state.with(state.<Direction>getProperty("facing"),RotationUtils.fromNMSRotation(args[1]).rotate(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState();}
    @Override public Object mirror(Object block,Object[] args){var state=BlockStateUtils.getNullableCustomBlockState(args[0]);return state==null?args[0]:state.with(state.<Direction>getProperty("facing"),net.momirealms.craftengine.core.util.Mirror.values()[((Enum<?>)args[1]).ordinal()].mirror(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState();}
    @Override public void tick(Object block,Object[] args){var pos=LocationUtils.fromBlockPos(args[2]);var controller=FirecrackerController.at(new Location(LevelProxy.INSTANCE.getWorld(args[1]),pos.x(),pos.y(),pos.z()));if(controller!=null)controller.tick();}
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){
        if(!plugin.isEnabled()||context.getPlayer()==null)return InteractionResult.FAIL;var actor=(Player)context.getPlayer().platformPlayer();var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        var controller=FirecrackerController.at(at);if(controller==null||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR||actor.getWorld()!=at.getWorld()||actor.getLocation().distanceSquared(at.clone().add(.5,.5,.5))>64)return InteractionResult.FAIL;
        var slot=context.getHand()==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;var held=actor.getInventory().getItem(slot);if(!"minecraft:flint_and_steel".equals(Items.id(held)))return InteractionResult.PASS;
        if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,at))return InteractionResult.FAIL;
        if(!controller.ignite())return InteractionResult.FAIL;at.getWorld().playSound(at,Sound.ITEM_FLINTANDSTEEL_USE,SoundCategory.BLOCKS,1,1);if(actor.getGameMode()!=GameMode.CREATIVE)actor.damageItemStack(slot,1);return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
