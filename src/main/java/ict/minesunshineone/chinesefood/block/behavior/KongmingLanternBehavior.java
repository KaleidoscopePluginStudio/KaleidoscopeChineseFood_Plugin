package ict.minesunshineone.chinesefood.block.behavior;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import ict.minesunshineone.chinesefood.entity.KongmingLanterns;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class KongmingLanternBehavior extends BukkitBlockBehavior {
    private final JavaPlugin plugin;
    private final KongmingLanterns lanterns;

    public KongmingLanternBehavior(BlockDefinition block, JavaPlugin plugin, KongmingLanterns lanterns) {
        super(block);
        this.plugin = plugin;
        this.lanterns = lanterns;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (context.getPlayer() == null) {
            return InteractionResult.FAIL;
        }
        Player actor = (Player) context.getPlayer().platformPlayer();
        var pos = context.getClickedPos();
        Location at = new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z());
        if (!canIgnite(actor, at)) {
            return InteractionResult.FAIL;
        }
        EquipmentSlot slot = context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        ItemStack held = actor.getInventory().getItem(slot).clone();
        String heldId = Items.id(held);
        boolean flintAndSteel = "minecraft:flint_and_steel".equals(heldId);
        if (!flintAndSteel && !"minecraft:fire_charge".equals(heldId)) {
            return InteractionResult.PASS;
        }
        // FAIL only stops CE processing; cancel vanilla ignition as well on a refused launch.
        if (!this.lanterns.canLaunch() || !hasPermissions(actor, at)) {
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
        if (!this.lanterns.launch(at.clone().add(0.5, 0.5, 0.5), new Vector(), actor.getUniqueId(),
                () -> canCommitLaunch(actor, at, slot, held, state)
                        && context.getPlayer().getItemInHand(context.getHand()).minecraftItem() == context.getItem().minecraftItem()
                        && CompatBridge.get().lanterns().removeLanternBlock(at))) {
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
        if (actor.getGameMode() != GameMode.CREATIVE) {
            if (flintAndSteel) {
                actor.damageItemStack(slot, 1);
            } else {
                context.getItem().shrink(1);
            }
        }
        CompatBridge.get().lanterns().launchSound(at);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private boolean isActorReady(Player actor, Location at) {
        return this.plugin.isEnabled()
                && KongmingLanterns.known(at)
                && Bukkit.isOwnedByCurrentRegion(actor)
                && actor.isValid()
                && !actor.isDead()
                && actor.getWorld() == at.getWorld();
    }

    private boolean canIgnite(Player actor, Location at) {
        return isActorReady(actor, at)
                && actor.getGameMode() != GameMode.SPECTATOR
                && actor.getLocation().distanceSquared(at.clone().add(0.5, 0.5, 0.5)) <= 64;
    }

    private boolean hasPermissions(Player actor, Location at) {
        var antiGrief = BukkitCraftEngine.instance().antiGriefProvider();
        return antiGrief.test(actor, Flag.INTERACT, at) && antiGrief.test(actor, Flag.BREAK, at);
    }

    private boolean canCommitLaunch(Player actor, Location at, EquipmentSlot slot, ItemStack held, ImmutableBlockState state) {
        return canIgnite(actor, at) && hasPermissions(actor, at)
                && actor.getInventory().getItem(slot).equals(held)
                && CraftEngineBlocks.getCustomBlockState(at.getBlock()) == state;
    }
}
