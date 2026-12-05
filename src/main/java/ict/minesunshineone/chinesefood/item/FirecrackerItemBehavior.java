package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.FirecrackerEffects;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.*;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.*;
import net.momirealms.craftengine.core.world.World;
import net.momirealms.craftengine.core.world.context.*;
import org.bukkit.inventory.EquipmentSlot;

public final class FirecrackerItemBehavior extends ict.minesunshineone.addons.item.GuardedBlockItemBehavior {
    private final FirecrackerProjectiles projectiles;
    public FirecrackerItemBehavior(FirecrackerProjectiles projectiles){super(Key.of(FirecrackerEffects.ID),Key.of(FirecrackerEffects.ID));this.projectiles=projectiles;}
    @Override public InteractionResult use(World world,Player player,InteractionHand hand){return player!=null&&projectiles.launch((org.bukkit.entity.Player)player.platformPlayer(),player.minecraftPlayer(),hand==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND)?InteractionResult.SUCCESS_AND_CANCEL:InteractionResult.FAIL;}
    @Override public InteractionResult useOnBlock(UseOnContext context){if(context.getPlayer()==null)return InteractionResult.FAIL;return context.getPlayer().isSecondaryUseActive()?super.useOnBlock(context):use(context.getLevel(),context.getPlayer(),context.getHand());}
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state,Item item){var next=super.updateBlockStateProperties(state,item);return next.with(next.<Direction>getProperty("facing"),Direction.NORTH);}
}
