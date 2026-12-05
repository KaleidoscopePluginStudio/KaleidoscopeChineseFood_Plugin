package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.FuUpdates;
import ict.minesunshineone.chinesefood.block.behavior.FuBehavior;
import net.momirealms.craftengine.bukkit.item.behavior.BlockItemBehavior;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.*;
import org.bukkit.*;

public final class FuItemBehavior extends BlockItemBehavior {
    public FuItemBehavior(){super(Key.of(FuBehavior.ID));}
    private boolean known(UseOnContext context,BlockPos pos){return FuUpdates.known(new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z()));}
    @Override public InteractionResult useOnBlock(UseOnContext context){if(!known(context,context.getClickedPos())||!known(context,context.getClickedPos().relative(context.getClickedFace())))return InteractionResult.FAIL;return super.useOnBlock(context);}
    @Override public InteractionResult place(BlockPlaceContext context){if(!known(context,context.getClickedPos())||!known(context,context.getClickedPos().relative(context.getClickedFace().opposite()))||context.getPlayer()==null||!Bukkit.isOwnedByCurrentRegion((org.bukkit.entity.Player)context.getPlayer().platformPlayer()))return InteractionResult.FAIL;return super.place(context);}
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state,Item item){return state;}
}
