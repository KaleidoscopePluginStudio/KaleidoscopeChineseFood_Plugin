package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.addons.block.NativeCropGrowth;
import ict.minesunshineone.addons.util.SourceItems;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.*;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.*;
import net.momirealms.craftengine.core.block.property.IntegerProperty;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelWriterProxy;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.inventory.*;
import java.util.*;

public final class EggplantBehavior extends BukkitBlockBehavior implements BonemealableBlock, RandomTickBlock {
    public static final String ID="kaleidoscope_chinesefood:eggplant_crop", FRUIT="kaleidoscope_chinesefood:eggplant", SEED="kaleidoscope_chinesefood:eggplant_seed";
    private final IntegerProperty age;
    private final CropBlockBehavior bonemeal;
    private static final Class<?> RAVAGER;
    static {try{RAVAGER=Class.forName("net.minecraft.world.entity.monster.Ravager");}catch(ClassNotFoundException error){throw new IllegalStateException("Native ravager class changed",error);}}
    public EggplantBehavior(BlockDefinition block,ConfigSection section){super(block);age=(IntegerProperty)block.<Integer>getProperty("age");bonemeal=CropBlockBehavior.FACTORY.create(block,section);}
    public static EggplantBehavior from(ImmutableBlockState state){return state==null?null:state.behavior().getFirst(EggplantBehavior.class);}
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state){return state.with(age,0);}
    @Override public boolean canRandomlyTick(ImmutableBlockState state){return state.get(age)<7;}
    @Override public void randomTick(Object block,Object[] args){NativeCropGrowth.randomTick(blockDefinition,age,args);}
    @Override public boolean canSurvive(Object block,Object[] args){return CropBlockBehavior.getRawBrightness(args[1],args[2])>=8||NativeCropGrowth.canSeeSky(args[1],args[2]);}
    @Override public boolean isValidBonemealTarget(Object block,Object[] args){return bonemeal.isValidBonemealTarget(block,args);}
    @Override public boolean isBonemealSuccess(Object block,Object[] args){return true;}
    @Override public void performBonemeal(Object block,Object[] args){bonemeal.performBonemeal(block,args);}
    @Override public void entityInside(Object block,Object[] args){
        if(!RAVAGER.isInstance(args[3]))return;
        var actor=EntityProxy.INSTANCE.getBukkitEntity(args[3]);var world=LevelProxy.INSTANCE.getWorld(args[1]);var pos=LocationUtils.fromBlockPos(args[2]);var at=new Location(world,pos.x(),pos.y(),pos.z());
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!Bukkit.isOwnedByCurrentRegion(at)||actor.getWorld()!=world)return;
        var expected=BlockStateUtils.getOptionalCustomBlockState(args[0]).orElse(null);if(from(expected)!=this||CraftEngineBlocks.getCustomBlockState(at.getBlock())!=expected)return;
        if(!new io.papermc.paper.event.entity.EntityInsideBlockEvent(actor,at.getBlock()).callEvent()||!sameTrample(actor,at,expected))return;
        var event=new org.bukkit.event.entity.EntityChangeBlockEvent(actor,at.getBlock(),Material.AIR.createBlockData());
        event.setCancelled(!Boolean.TRUE.equals(world.getGameRuleValue(GameRule.MOB_GRIEFING)));event.callEvent();
        if(!event.isCancelled()&&sameTrample(actor,at,expected))LevelWriterProxy.INSTANCE.destroyBlock(args[1],args[2],true);
    }
    private boolean sameTrample(org.bukkit.entity.Entity actor,Location at,ImmutableBlockState state){return Bukkit.isOwnedByCurrentRegion(actor)&&Bukkit.isOwnedByCurrentRegion(at)&&actor.isValid()&&!actor.isDead()&&actor.getWorld()==at.getWorld()&&CraftEngineBlocks.getCustomBlockState(at.getBlock())==state;}
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){
        if(context.getPlayer()!=null&&(!Bukkit.isOwnedByCurrentRegion((Player)context.getPlayer().platformPlayer())||!Bukkit.isOwnedByCurrentRegion(location(context))))return InteractionResult.FAIL;
        if(context.getItem().id().asString().equals("kaleidoscopecookery:sickle"))return InteractionResult.PASS;
        if(state.get(age)==7&&context.getPlayer()!=null){
            var at=location(context);var actor=(Player)context.getPlayer().platformPlayer();
            return harvest(actor,at,state,false,context.getHand()==net.momirealms.craftengine.core.entity.player.InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND)?InteractionResult.SUCCESS_AND_CANCEL:InteractionResult.FAIL;
        }
        return bonemeal.useOnBlock(context,state);
    }
    private static Location location(UseOnContext context){var pos=context.getClickedPos();return new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());}
    private boolean unchanged(Player actor,Location before,Location at,ImmutableBlockState expected){
        return Bukkit.isOwnedByCurrentRegion(actor)&&Bukkit.isOwnedByCurrentRegion(at)&&actor.isValid()&&!actor.isDead()&&actor.getGameMode()!=GameMode.SPECTATOR
            &&actor.getWorld()==at.getWorld()&&actor.getLocation().distanceSquared(before)==0&&CraftEngineBlocks.getCustomBlockState(at.getBlock())==expected;
    }
    public boolean harvest(Player actor,Location at,ImmutableBlockState expected,boolean sickle,EquipmentSlot hand){
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!Bukkit.isOwnedByCurrentRegion(at)||expected.get(age)!=7)return false;
        var before=actor.getLocation();
        if(!unchanged(actor,before,at,expected)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.BREAK,at)||!unchanged(actor,before,at,expected)
            ||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,at)||!unchanged(actor,before,at,expected))return false;
        var fruit=SourceItems.create(FRUIT,1);var seed=sickle?SourceItems.create(SEED,1):null;if(fruit==null||sickle&&seed==null)return false;
        var drops=new ArrayList<ItemStack>();drops.add(fruit);if(seed!=null)drops.add(seed);
        var event=new PlayerHarvestBlockEvent(actor,at.getBlock(),hand,drops);
        if(!event.callEvent()||!unchanged(actor,before,at,expected))return false;
        var next=expected.with(age,sickle?0:5);if(!CraftEngineBlocks.place(at,next,false))return false;
        if(!unchanged(actor,before,at,next)){if(Bukkit.isOwnedByCurrentRegion(at)&&CraftEngineBlocks.getCustomBlockState(at.getBlock())==next)CraftEngineBlocks.place(at,expected,false);return false;}
        if(Boolean.TRUE.equals(at.getWorld().getGameRuleValue(GameRule.DO_TILE_DROPS)))for(var drop:event.getItemsHarvested())if(drop!=null&&!drop.isEmpty())at.getWorld().dropItemNaturally(at.clone().add(.5,.5,.5),drop);
        at.getWorld().playSound(at,Sound.BLOCK_CROP_BREAK,SoundCategory.BLOCKS,1,1);return true;
    }
}
