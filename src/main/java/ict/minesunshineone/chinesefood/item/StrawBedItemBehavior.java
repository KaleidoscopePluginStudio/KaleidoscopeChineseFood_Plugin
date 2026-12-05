package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.StrawBedStructure;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import java.util.List;

public final class StrawBedItemBehavior extends ict.minesunshineone.addons.item.GuardedBlockItemBehavior {
    private static final class Rejected extends RuntimeException{}
    private final ThreadLocal<BlockPlaceContext> active=new ThreadLocal<>();
    private final java.util.function.BooleanSupplier enabled;
    public StrawBedItemBehavior(java.util.function.BooleanSupplier enabled){super(Key.of(StrawBedStructure.ID),Key.of(StrawBedStructure.ID));this.enabled=enabled;}
    @Override public InteractionResult place(BlockPlaceContext context){
        var pos=context.getClickedPos();var facing=context.getHorizontalDirection();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());var other=at.clone().add(facing.stepX(),0,facing.stepZ());
        if(!enabled.getAsBoolean()||active.get()!=null||!StrawBedStructure.known(at)||!StrawBedStructure.known(other))return InteractionResult.FAIL;
        active.set(context);
        try(var scope=StrawBedStructure.edit(at,other)){return super.place(context);}
        catch(Rejected rejected){return InteractionResult.FAIL;}catch(RuntimeException error){throw error;}catch(Exception error){throw new IllegalStateException(error);}finally{active.remove();}
    }
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state,Item item){var result=super.updateBlockStateProperties(state,item);return result.with(result.<String>getProperty("part"),"foot").with(result.<Boolean>getProperty("occupied"),false);}
    @Override protected boolean placeBlock(Location at,ImmutableBlockState foot,List<BlockState> revert){
        var context=active.get();if(context==null)throw new IllegalStateException("Bed placement context missing");var other=StrawBedStructure.other(at,foot);
        var actor=(org.bukkit.entity.Player)context.getPlayer().platformPlayer();
        if(!StrawBedStructure.known(other)||!other.getWorld().getWorldBorder().isInside(other)||!context.getLevel().getBlock(context.getClickedPos().relative(StrawBedStructure.facing(foot))).canBeReplaced(context)
            ||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.PLACE,other))throw new Rejected();
        revert.add(other.getBlock().getState());
        if(!super.placeBlock(at,foot,revert))throw new Rejected();
        if(!CraftEngineBlocks.place(other,foot.with(foot.<String>getProperty("part"),"head"),false)){for(var previous:revert)previous.update(true,false);throw new Rejected();}
        return true;
    }
}
