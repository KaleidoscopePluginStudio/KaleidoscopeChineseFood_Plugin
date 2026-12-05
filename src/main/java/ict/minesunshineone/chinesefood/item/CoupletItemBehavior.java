package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.*;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.*;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Levelled;
import java.util.*;
import java.util.function.BooleanSupplier;

public final class CoupletItemBehavior extends ict.minesunshineone.addons.item.GuardedBlockItemBehavior {
    private static final class Rejected extends RuntimeException{}
    private static final class Placement{final BlockPlaceContext context;final BlockState previous;BlockState upperPrevious;ImmutableBlockState placed,upper;ict.minesunshineone.chinesefood.block.entity.CoupletController primaryController,upperController;boolean fresh;Placement(BlockPlaceContext context,BlockState previous){this.context=context;this.previous=previous;}}
    private static final ThreadLocal<Placement> ACTIVE=new ThreadLocal<>();private final BooleanSupplier enabled;
    public CoupletItemBehavior(BooleanSupplier enabled){super(Key.of(CoupletGroups.ID),Key.of(CoupletGroups.ID));this.enabled=enabled;}
    public static boolean sourceWater(Location at){return at.getBlock().getType()==Material.WATER&&at.getBlock().getBlockData() instanceof Levelled level&&level.getLevel()==0;}
    @Override public InteractionResult place(BlockPlaceContext context){if(!enabled.getAsBoolean()||ACTIVE.get()!=null)return InteractionResult.FAIL;var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());if(!BannerGroups.known(at))return InteractionResult.FAIL;var placement=new Placement(context,at.getBlock().getState());ACTIVE.set(placement);
        try{return super.place(context);}catch(Rejected rejected){rollback(at,placement);return InteractionResult.FAIL;}catch(RuntimeException error){rollback(at,placement);throw error;}finally{ACTIVE.remove();}}
    private static void rollback(Location at,Placement placement){if(BannerGroups.known(at)&&placement.placed!=null&&CraftEngineBlocks.getCustomBlockState(at.getBlock())==placement.placed&&CoupletGroups.controller(at)==placement.primaryController)placement.previous.update(true,false);var other=at.clone().add(0,1,0);if(placement.upper!=null&&placement.upperPrevious!=null&&BannerGroups.known(other)&&CraftEngineBlocks.getCustomBlockState(other.getBlock())==placement.upper&&CoupletGroups.controller(other)==placement.upperController)placement.upperPrevious.update(true,false);}
    @Override protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state,Item item){var next=super.updateBlockStateProperties(state,item);var context=ACTIVE.get().context;var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());return next.with(next.<String>getProperty("part"),"lower").with(next.<Boolean>getProperty("waterlogged"),sourceWater(at));}
    @Override protected boolean placeBlock(Location at,ImmutableBlockState state,List<BlockState> revert){var placement=ACTIVE.get();if(placement==null)throw new IllegalStateException("Couplet placement scope missing");var facing=state.get(state.<Direction>getProperty("facing"));var plan=CoupletGroups.plan(at,facing);if(plan==null||!BannerGroups.supports(at,facing))throw new Rejected();placement.fresh=plan.fresh();
        var actor=(org.bukkit.entity.Player)placement.context.getPlayer().platformPlayer();var above=at.clone().add(0,1,0);if(placement.fresh){var pos=placement.context.getClickedPos().relative(Direction.UP);if(!BannerGroups.known(above)||above.getBlockY()>=above.getWorld().getMaxHeight()||!above.getWorld().getWorldBorder().isInside(above)||!placement.context.getLevel().getBlock(pos).canBeReplaced(placement.context)||!BannerGroups.supports(above,facing)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.PLACE,above))throw new Rejected();placement.upperPrevious=above.getBlock().getState();
            var upper=state.with(state.<String>getProperty("part"),"upper");var build=new org.bukkit.event.block.BlockCanBuildEvent(above.getBlock(),actor,BlockStateUtils.fromBlockData(upper.customBlockState().minecraftState()),true,placement.context.getHand()==net.momirealms.craftengine.core.entity.player.InteractionHand.MAIN_HAND?org.bukkit.inventory.EquipmentSlot.HAND:org.bukkit.inventory.EquipmentSlot.OFF_HAND);Bukkit.getPluginManager().callEvent(build);
            if(!build.isBuildable()||!BannerGroups.known(above)||!above.getBlock().getBlockData().equals(placement.upperPrevious.getBlockData())||!BannerGroups.supports(above,facing))throw new Rejected();revert.add(placement.upperPrevious);}
        state=state.with(state.<Boolean>getProperty("waterlogged"),sourceWater(at));if(!super.placeBlock(at,state,revert))throw new Rejected();placement.placed=state;placement.primaryController=CoupletGroups.controller(at);
        if(placement.fresh){placement.upper=state.with(state.<String>getProperty("part"),"upper").with(state.<Boolean>getProperty("waterlogged"),sourceWater(above));if(!CraftEngineBlocks.place(above,placement.upper,false))throw new Rejected();placement.upperController=CoupletGroups.controller(above);}return true;
    }
    public static void finish(Location at){var placement=ACTIVE.get();if(placement==null)throw new IllegalStateException("Couplet placement scope missing");var actor=(org.bukkit.entity.Player)placement.context.getPlayer().platformPlayer();var controller=CoupletGroups.controller(at);if(controller==null||controller!=placement.primaryController||!BannerGroups.supports(at,controller.facing())||placement.fresh&&(CraftEngineBlocks.getCustomBlockState(at.clone().add(0,1,0).getBlock())!=placement.upper||CoupletGroups.controller(at.clone().add(0,1,0))!=placement.upperController||!BannerGroups.supports(at.clone().add(0,1,0),controller.facing()))||!CoupletGroups.join(controller,actor,placement.fresh))throw new Rejected();}
}
