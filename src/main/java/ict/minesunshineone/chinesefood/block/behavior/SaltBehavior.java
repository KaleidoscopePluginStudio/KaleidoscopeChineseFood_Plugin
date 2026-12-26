package ict.minesunshineone.chinesefood.block.behavior;

import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.RotationUtils;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.*;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

public final class SaltBehavior extends BukkitBlockBehavior {
    public static final String ID="kaleidoscope_chinesefood:salt_block",ITEM="kaleidoscope_chinesefood:salt";
    public SaltBehavior(BlockDefinition block){super(block);}
    public static boolean salt(ImmutableBlockState state){return state!=null&&state.behavior().getFirst(SaltBehavior.class)!=null;}
    @Override public Object rotate(Object block,Object[] args){var state=BlockStateUtils.getOptionalCustomBlockState(args[0]).orElse(null);return salt(state)?state.with(state.<Direction>getProperty("facing"),RotationUtils.fromNMSRotation(args[1]).rotate(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];}
    @Override public Object mirror(Object block,Object[] args){var state=BlockStateUtils.getOptionalCustomBlockState(args[0]).orElse(null);return salt(state)?state.with(state.<Direction>getProperty("facing"),net.momirealms.craftengine.core.util.Mirror.values()[((Enum<?>)args[1]).ordinal()].mirror(state.get(state.<Direction>getProperty("facing")))).customBlockState().minecraftState():args[0];}
    @Override public boolean canBeReplaced(BlockPlaceContext context,ImmutableBlockState state){return context.getItem().id().asString().equals(ITEM)&&state.get(state.<Integer>getProperty("stack_count"))<3;}
    @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context,ImmutableBlockState state){
        var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        if(!Bukkit.isOwnedByCurrentRegion(at))return null;
        var current=CraftEngineBlocks.getCustomBlockState(at.getBlock());
        if(salt(current)){int count=current.get(current.<Integer>getProperty("stack_count"));return count<3?current.with(current.<Integer>getProperty("stack_count"),count+1):null;}
        return state.with(state.<Integer>getProperty("stack_count"),0).with(state.<Direction>getProperty("facing"),context.getHorizontalDirection().opposite());
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context,ImmutableBlockState state){
        return context.getPlayer()!=null&&Bukkit.isOwnedByCurrentRegion((Player)context.getPlayer().platformPlayer())&&context.getPlayer().getItemInHand(InteractionHand.MAIN_HAND).isEmpty();
    }
    @Override public InteractionResult useWithoutItem(UseOnContext context,ImmutableBlockState state){
        if(context.getPlayer()==null||context.getHand()!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        var actor=(Player)context.getPlayer().platformPlayer();var pos=context.getClickedPos();var at=new Location((World)context.getLevel().platformWorld(),pos.x(),pos.y(),pos.z());
        if(!Bukkit.isOwnedByCurrentRegion(actor)||!Bukkit.isOwnedByCurrentRegion(at))return InteractionResult.FAIL;
        if(!actor.getInventory().getItemInMainHand().isEmpty())return InteractionResult.PASS;
        if (!ready(actor, at, state)) return InteractionResult.FAIL;
        if (!BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, at)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.BREAK, at)
                || !ready(actor, at, state)) {
            return InteractionResult.FAIL;
        }
        var item = Items.create(ITEM, 1);
        if (item == null) return InteractionResult.FAIL;
        int count = state.get(state.<Integer>getProperty("stack_count"));
        ImmutableBlockState next = count == 0 ? null : state.with(state.<Integer>getProperty("stack_count"), count - 1);
        boolean giveDrop = true;
        if (next == null) {
            var event = new BlockBreakEvent(at.getBlock(), actor);
            event.callEvent();
            if (event.isCancelled() || !ready(actor, at, state)) {
                return InteractionResult.FAIL;
            }
            giveDrop = event.isDropItems() && actor.getGameMode() != GameMode.CREATIVE;
        }
        if (!(next == null ? CraftEngineBlocks.remove(at.getBlock()) : CraftEngineBlocks.place(at, next, false))) {
            return InteractionResult.FAIL;
        }
        if (!ready(actor, at, next)) {
            if (Bukkit.isOwnedByCurrentRegion(at) && matchesBlockState(at, next)) {
                CraftEngineBlocks.place(at, state, false);
            }
            return InteractionResult.FAIL;
        }
        if (next == null) {
            at.getWorld().sendGameEvent(actor, GameEvent.BLOCK_DESTROY, at.toVector());
        }
        if (giveDrop) {
            actor.getInventory().addItem(item).values().forEach(left -> actor.getWorld().dropItem(actor.getLocation(), left));
        }
        at.getWorld().playSound(at, Sound.ENTITY_ITEM_FRAME_REMOVE_ITEM, SoundCategory.BLOCKS, 0.9f, 1);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private boolean isOwnedActor(Player actor, Location at) {
        return Bukkit.isOwnedByCurrentRegion(actor)
                && Bukkit.isOwnedByCurrentRegion(at)
                && actor.isValid()
                && !actor.isDead()
                && actor.getGameMode() != GameMode.SPECTATOR
                && actor.getWorld() == at.getWorld();
    }

    private boolean matchesBlockState(Location at, ImmutableBlockState state) {
        return CraftEngineBlocks.getCustomBlockState(at.getBlock()) == state
                && (state != null || at.getBlock().getType().isAir());
    }

    private boolean ready(Player actor, Location at, ImmutableBlockState state) {
        return isOwnedActor(actor, at)
                && actor.getInventory().getItemInMainHand().isEmpty()
                && matchesBlockState(at, state);
    }
}
