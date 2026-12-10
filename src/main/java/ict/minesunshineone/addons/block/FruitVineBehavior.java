package ict.minesunshineone.addons.block;

import ict.minesunshineone.addons.util.SourceItems;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.block.behavior.AbstractCanSurviveBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.block.behavior.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.core.BlockPosProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.*;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.SupportTypeProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import org.bukkit.*;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** Constant-work native random ticks; no vine-height scan and no per-plant task. */
public class FruitVineBehavior extends AbstractCanSurviveBlockBehavior implements RandomTickBlock,BonemealableBlock {
    public record Profile(String head,String body,String fruit,Direction growth,boolean cave) {}
    private final Profile profile;
    private final boolean head;
    public FruitVineBehavior(BlockDefinition block,boolean head,Profile profile){super(block,1);this.head=head;this.profile=profile;}
    private static int age(Object level){return ((LevelAccessor)level).getRandom().nextInt(25);}
    public static FruitVineBehavior from(ImmutableBlockState state){return state==null?null:state.behavior().getFirst(FruitVineBehavior.class);}
    private static Object relative(Object pos,Direction direction){return BlockPosProxy.INSTANCE.relative(pos,DirectionUtils.toNMSDirection(direction));}
    private static boolean berry(ImmutableBlockState state){return state.get(state.<Boolean>getProperty("berries"));}
    private static ImmutableBlockState berries(ImmutableBlockState state,boolean value){return state.with(state.<Boolean>getProperty("berries"),value);}
    private ImmutableBlockState part(boolean head,boolean berries,Object level){var block=CraftEngineBlocks.byId(Key.of(head?profile.head:profile.body));if(block==null)return null;var state=berries(block.defaultState(),berries);return head?state.with(state.<Integer>getProperty("age"),age(level)):state;}
    private boolean vine(Object raw){var state=BlockStateUtils.getNullableCustomBlockState(raw);return state!=null&&(state.owner().value().id().asString().equals(profile.head)||state.owner().value().id().asString().equals(profile.body));}
    public static boolean known(Location at){return at.getBlockY()>=at.getWorld().getMinHeight()&&at.getBlockY()<at.getWorld().getMaxHeight()&&at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at);}
    private static Location location(Object level,Object pos){var p=LocationUtils.fromBlockPos(pos);return new Location(LevelProxy.INSTANCE.getWorld(level),p.x(),p.y(),p.z());}
    private static boolean ready(Object level,Object pos,ImmutableBlockState expected){return known(location(level,pos))&&BlockStateUtils.getNullableCustomBlockState(BlockGetterProxy.INSTANCE.getBlockState(level,pos))==expected;}
    @Override public void onPlace(Object block,Object[] args){} // Source only schedules a survival check after losing its support.
    @Override protected boolean canSurvive(Object block,Object state,Object level,Object pos){
        Object support=relative(pos,profile.growth.opposite()),raw=BlockGetterProxy.INSTANCE.getBlockState(level,support);
        return vine(raw)||BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isFaceSturdy(raw,level,support,DirectionUtils.toNMSDirection(profile.growth),SupportTypeProxy.FULL);
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state){
        Object level=context.getLevel().minecraftWorld(),pos=LocationUtils.toBlockPos(context.getClickedPos());
        if(!known(location(level,pos)))return null;
        return part(!vine(BlockGetterProxy.INSTANCE.getBlockState(level,relative(pos,profile.growth))),false,level);
    }
    @Override public Object updateShape(Object block,Object[] args){
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);if(from(state)!=this)return args[0];
        var direction=DirectionUtils.fromNMSDirection(args[updateShape$direction]);Object level=args[updateShape$level],pos=args[updateShape$blockPos];
        if(direction==profile.growth.opposite()&&!canSurvive(block,args[0],level,pos))LevelAccessorProxy.INSTANCE.scheduleTick$0(level,pos,block,1);
        if(direction==profile.growth&&head==vine(args[updateShape$neighborState])){
            var converted=part(!head,profile.cave&&berry(state),level);if(converted!=null)return converted.customBlockState().minecraftState();
        }
        return args[0];
    }
    @Override public boolean canRandomlyTick(ImmutableBlockState state){return head&&state.get(state.<Integer>getProperty("age"))<25;}
    @Override public void randomTick(Object block,Object[] args){
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);if(from(state)!=this||!canRandomlyTick(state)||!ready(args[1],args[2],state))return;
        if(((RandomSource)args[3]).nextDouble()>=0.1)return;
        Object target=relative(args[2],profile.growth);if(!known(location(args[1],target))||!BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(BlockGetterProxy.INSTANCE.getBlockState(args[1],target)))return;
        LevelAccessor level=(LevelAccessor)args[1];
        boolean fruit=profile.cave?level.getRandom().nextFloat()<0.11f:berry(state);
        var next=berries(state,fruit).with(state.<Integer>getProperty("age"),state.get(state.<Integer>getProperty("age"))+1);
        CraftEventFactory.handleBlockSpreadEvent(level,(BlockPos)args[2],(BlockPos)target,(BlockState)next.customBlockState().minecraftState(),UpdateFlags.UPDATE_ALL);
    }
    @Override public boolean isValidBonemealTarget(Object block,Object[] args){var state=BlockStateUtils.getNullableCustomBlockState(args[2]);return from(state)==this&&(!profile.cave||!berry(state));}
    @Override public boolean isBonemealSuccess(Object block,Object[] args){return true;}
    @Override public void performBonemeal(Object block,Object[] args){
        var state=BlockStateUtils.getNullableCustomBlockState(args[3]);if(from(state)!=this||!ready(args[0],args[2],state))return;
        boolean harvest=berry(state);if(harvest&&profile.cave)return;
        var next=berries(state,!harvest).customBlockState().minecraftState();
        if(!LevelWriterProxy.INSTANCE.setBlock(args[0],args[2],next,UpdateFlags.UPDATE_CLIENTS))return;
        if(harvest){
            var fruit=SourceItems.create(profile.fruit,1);
            // The source fertilizer path has no player in its game event, even when a player used the fertilizer.
            VineNativeFeedback.harvested(args[0],args[2],null,next,fruit==null?List.of():List.of(fruit));
        }
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context,ImmutableBlockState state){return head&&canRandomlyTick(state)&&context.getItem().id().asString().equals("minecraft:shears");}
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state){
        if(context.getPlayer()==null)return InteractionResult.PASS;
        Player actor=(Player)context.getPlayer().platformPlayer();
        Object level=context.getLevel().minecraftWorld(),pos=LocationUtils.toBlockPos(context.getClickedPos());
        Location at=location(level,pos);
        if(!isActorReady(actor,at)||!ready(level,pos,state))return InteractionResult.FAIL;
        EquipmentSlot slot=context.getHand()==InteractionHand.MAIN_HAND?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;
        Location before=actor.getLocation();ItemStack held=actor.getInventory().getItem(slot).clone();
        boolean secondary=actor.isSneaking()&&(!actor.getInventory().getItemInMainHand().isEmpty()||!actor.getInventory().getItemInOffHand().isEmpty());
        boolean shear=head&&SourceItems.id(held).equals("minecraft:shears")&&canRandomlyTick(state)&&(secondary||context.getHand()==InteractionHand.OFF_HAND||!berry(state));
        if(!shear&&(context.getHand()!=InteractionHand.MAIN_HAND||secondary))return InteractionResult.PASS;
        if(!shear&&!berry(state))return InteractionResult.PASS;
        if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,at)||!same(actor,at,before,held,slot,state))return InteractionResult.FAIL;
        if(shear){
            VineNativeFeedback.beforeShear(actor,pos,held);
            if(!same(actor,at,before,held,slot,state))return InteractionResult.FAIL;
            var next=state.with(state.<Integer>getProperty("age"),25);
            if(!CraftEngineBlocks.place(at,next,false))return InteractionResult.FAIL;
            VineNativeFeedback.sheared(level,pos,actor,next.customBlockState().minecraftState(),state.visualBlockState().minecraftState());
            context.getItem().hurtAndBreak(1,context.getPlayer(),context.getHand()==InteractionHand.MAIN_HAND?net.momirealms.craftengine.core.entity.EquipmentSlot.MAINHAND:net.momirealms.craftengine.core.entity.EquipmentSlot.OFFHAND);
        }else{
            var fruit=SourceItems.create(profile.fruit,1);if(fruit==null)return InteractionResult.FAIL;
            var event=new PlayerHarvestBlockEvent(actor,at.getBlock(),EquipmentSlot.HAND,new ArrayList<>(List.of(fruit)));event.callEvent();
            if(event.isCancelled()||!same(actor,at,before,held,slot,state))return InteractionResult.FAIL;
            var next=berries(state,false);
            if(!CraftEngineBlocks.place(at,next,false))return InteractionResult.FAIL;
            VineNativeFeedback.harvested(level,pos,actor,next.customBlockState().minecraftState(),event.getItemsHarvested());
        }
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private static boolean isActorReady(Player actor, Location at) {
        return Bukkit.isOwnedByCurrentRegion(actor)
                && known(at)
                && actor.isValid()
                && !actor.isDead()
                && actor.getGameMode() != GameMode.SPECTATOR
                && actor.getWorld() == at.getWorld();
    }

    private static boolean same(Player actor, Location at, Location before, ItemStack held, EquipmentSlot slot, ImmutableBlockState state) {
        return isActorReady(actor, at)
                && actor.getLocation().distanceSquared(before) == 0
                && actor.getInventory().getItem(slot).equals(held)
                && CraftEngineBlocks.getCustomBlockState(at.getBlock()) == state;
    }

    @Override public InteractionResult useWithoutItem(UseOnContext context,ImmutableBlockState state){return useOnBlock(context,state);}
}
