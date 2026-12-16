package ict.minesunshineone.chinesefood.block.behavior;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import net.kaleidoscope.lib.item.Items;
import ict.minesunshineone.chinesefood.item.MooncakeRules;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;

public final class MooncakeBehavior extends BukkitBlockBehavior {
    public static final String ITEM = "kaleidoscope_chinesefood:mooncake", BLOCK = "kaleidoscope_chinesefood:mooncake_block";
    public MooncakeBehavior(BlockDefinition definition) { super(definition); }
    public static boolean mooncake(ImmutableBlockState state) { return state != null && state.owner().value().id().asString().equals(BLOCK); }
    private static Location location(UseOnContext context) { var pos = context.getClickedPos(); return new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z()); }
    private static boolean allowed(UseOnContext context) {
        Location location = location(context); if (!Bukkit.isOwnedByCurrentRegion(location)) return false;
        if (context.getPlayer() == null) return true;
        Player player = (Player) context.getPlayer().platformPlayer();
        return Bukkit.isOwnedByCurrentRegion(player) && player.getGameMode() != GameMode.SPECTATOR
                && BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, location);
    }
    public static InteractionResult append(UseOnContext context, ImmutableBlockState state, boolean sound) {
        if (!ItemPolicy.placeable(ITEM) || !allowed(context) || !mooncake(state) || CraftEngineBlocks.getCustomBlockState(location(context).getBlock()) != state
                || context.getItem().isEmpty() || !context.getItem().id().asString().equals(ITEM)) return InteractionResult.FAIL;
        var count = state.<Integer>getProperty("stack_count"); int current = state.get(count);
        if (current >= 4 || !CraftEngineBlocks.place(location(context), state.with(count, current + 1), false)) return InteractionResult.FAIL;
        if (context.getPlayer() == null || ((Player) context.getPlayer().platformPlayer()).getGameMode() != GameMode.CREATIVE) context.getItem().shrink(1);
        if (sound) location(context).getWorld().playSound(location(context), Sound.ENTITY_ITEM_FRAME_ADD_ITEM, SoundCategory.BLOCKS, 1, 1);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
    @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context, ImmutableBlockState state) {
        if (context.getPlayer() == null) return false;
        Player player = (Player) context.getPlayer().platformPlayer();
        if (!Bukkit.isOwnedByCurrentRegion(player)) return false;
        return player.getInventory().getItemInMainHand().isEmpty() && player.getInventory().getItemInOffHand().isEmpty();
    }
    @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!allowed(context) || CraftEngineBlocks.getCustomBlockState(location(context).getBlock()) != state) return InteractionResult.FAIL;
        Player player = (Player) context.getPlayer().platformPlayer();
        var count = state.<Integer>getProperty("stack_count"); int current = state.get(count);
        var action = MooncakeRules.action(current, Items.id(player.getInventory().getItemInMainHand()).equals(ITEM), player.getInventory().getItemInOffHand().isEmpty());
        if (action == MooncakeRules.Action.ADD) return append(context, state, true);
        if (action == MooncakeRules.Action.PASS) return InteractionResult.PASS;
        var give = Items.create(ITEM, 1); if (give == null) return InteractionResult.FAIL;
        Location location = location(context);
        boolean changed = current == 0 ? CraftEngineBlocks.remove(location.getBlock()) : CraftEngineBlocks.place(location, state.with(count, current - 1), false);
        if (!changed) return InteractionResult.FAIL;
        player.getInventory().addItem(give).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.getWorld().playSound(location, Sound.ENTITY_ITEM_FRAME_REMOVE_ITEM, SoundCategory.BLOCKS, .9f, 1);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
