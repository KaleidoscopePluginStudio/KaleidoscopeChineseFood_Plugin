package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.addons.util.SourceItems;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.plugin.context.ContextHolder;
import net.momirealms.craftengine.core.plugin.context.parameter.DirectContextParameters;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Mirror;
import net.momirealms.craftengine.core.world.WorldPosition;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import java.lang.invoke.*;

/** Kitchen PlateBlock semantics; only CE state and actual interactions perform work. */
public final class ApplePlatterBehavior extends BukkitBlockBehavior implements net.momirealms.craftengine.core.block.behavior.PathFindingBlock {
    public static final String GOLDEN="kaleidoscope_chinesefood:golden_apple_platter",ENCHANTED="kaleidoscope_chinesefood:enchanted_golden_apple_platter";
    private static final MethodHandle DROP=dropHandle();
    private final String serving;
    public ApplePlatterBehavior(BlockDefinition block,boolean enchanted) { super(block);serving=enchanted?"minecraft:enchanted_golden_apple":"minecraft:golden_apple"; }
    private static MethodHandle dropHandle() {
        try{return MethodHandles.publicLookup().findStatic(Class.forName("net.minecraft.world.level.block.Block"),"popResourceFromFace",MethodType.methodType(void.class,
            Class.forName("net.minecraft.world.level.Level"),Class.forName("net.minecraft.core.BlockPos"),Class.forName("net.minecraft.core.Direction"),Class.forName("net.minecraft.world.item.ItemStack")));}
        catch(ReflectiveOperationException failure){throw new ExceptionInInitializerError(failure);}
    }
    public static ApplePlatterBehavior from(ImmutableBlockState state) { return state==null?null:state.behavior().getFirst(ApplePlatterBehavior.class); }
    public static boolean known(Location at) { return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at); }
    @Override public boolean isPathFindable(Object block,Object[] args) { return false; }
    @Override public Object rotate(Object block,Object[] args) {
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);
        return from(state)==this?state.with(state.<Direction>getProperty("facing"),RotationUtils.fromNMSRotation(args[1]).rotate(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];
    }
    @Override public Object mirror(Object block,Object[] args) {
        var state=BlockStateUtils.getNullableCustomBlockState(args[0]);
        return from(state)==this?state.with(state.<Direction>getProperty("facing"),Mirror.values()[((Enum<?>)args[1]).ordinal()].mirror(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];
    }
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state) {
        return state.with(state.<Integer>getProperty("servings"),4).with(state.<Direction>getProperty("facing"),context.getHorizontalDirection().opposite());
    }
    private boolean ready(Player actor,Location at,ImmutableBlockState state,ItemStack held,Location before) {
        return Bukkit.isOwnedByCurrentRegion(actor)&&known(at)&&actor.isValid()&&!actor.isDead()&&actor.getGameMode()!=GameMode.SPECTATOR
            &&actor.getWorld()==at.getWorld()&&actor.getLocation().distanceSquared(before)==0&&actor.getInventory().getItemInMainHand().equals(held)
            &&CraftEngineBlocks.getCustomBlockState(at.getBlock())==state;
    }
    @Override public InteractionResult useOnBlock(UseOnContext context,ImmutableBlockState state) {
        if(context.getPlayer()==null||context.getHand()!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        var actor=(Player)context.getPlayer().platformPlayer();if(!Bukkit.isOwnedByCurrentRegion(actor))return InteractionResult.FAIL;
        var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        var held=actor.getInventory().getItemInMainHand().clone();var before=actor.getLocation();
        if(!ready(actor,at,state,held,before)||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,at)||!ready(actor,at,state,held,before))return InteractionResult.FAIL;
        var property=state.<Integer>getProperty("servings");int count=state.get(property);
        if(count<4&&SourceItems.id(held).equals(serving)) {
            if(!CraftEngineBlocks.place(at,state.with(property,count+1),false))return InteractionResult.FAIL;
            // Source PlateBlock consumes refills in creative mode too.
            context.getItem().shrink(1);at.getWorld().playSound(at,Sound.ENTITY_ITEM_FRAME_ADD_ITEM,SoundCategory.BLOCKS,1,1);
        } else if(count>0) {
            var give=SourceItems.create(serving,1);if(give==null)return InteractionResult.FAIL;
            if(!CraftEngineBlocks.place(at,state.with(property,count-1),false))return InteractionResult.FAIL;
            if(held.isEmpty())actor.getInventory().addItem(give).values().forEach(left->actor.getWorld().dropItem(actor.getLocation(),left));
            else {
                try{DROP.invoke(context.getLevel().minecraftWorld(),LocationUtils.toBlockPos(pos),DirectionUtils.toNMSDirection(Direction.UP),ItemStackUtils.wrap(give).minecraftItem());}
                catch(Throwable failure){throw new IllegalStateException("Cannot eject platter serving",failure);}
            }
            at.getWorld().playSound(at,Sound.ENTITY_ITEM_FRAME_REMOVE_ITEM,SoundCategory.BLOCKS,1,1);
        } else {
            if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.BREAK,at)||!ready(actor,at,state,held,before))return InteractionResult.FAIL;
            var event=new BlockBreakEvent(at.getBlock(),actor);event.callEvent();
            if(event.isCancelled()||!ready(actor,at,state,held,before))return InteractionResult.FAIL;
            var position=new WorldPosition(context.getLevel(),at.getX()+.5,at.getY()+.5,at.getZ()+.5);
            var drops=state.getDrops(ContextHolder.builder().withParameter(DirectContextParameters.CUSTOM_BLOCK_STATE,state).withParameter(DirectContextParameters.POSITION,position).build(),context.getLevel(),context.getPlayer());
            if(!CraftEngineBlocks.remove(at.getBlock(),actor,false,false,true))return InteractionResult.FAIL;
            if(event.isDropItems()&&Boolean.TRUE.equals(at.getWorld().getGameRuleValue(GameRule.DO_TILE_DROPS)))for(var drop:drops)context.getLevel().dropItemNaturally(position,drop);
            at.getWorld().sendGameEvent(actor,GameEvent.BLOCK_DESTROY,at.toVector());
        }
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
    @Override public InteractionResult useWithoutItem(UseOnContext context,ImmutableBlockState state) { return useOnBlock(context,state); }
}
