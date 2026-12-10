package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.FuBehavior;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.plugin.user.BukkitServerPlayer;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Dry wall-decoration placement and protection of the actual native water pickup cell. */
public final class WallDecorationBucket implements Listener {
    private final Plugin owner;
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    public WallDecorationBucket(Plugin owner) {
        this.owner = Objects.requireNonNull(owner);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrain(PlayerBucketFillEvent event) {
        Player player = event.getPlayer();
        Block target = event.getBlock();
        if (event.getBucket() != Material.BUCKET || target.getWorld() != player.getWorld()
                || !Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(target)) {
            return;
        }
        ImmutableBlockState state = CraftEngineBlocks.getCustomBlockState(target);
        if (state == null || state.isEmpty() || !wallDecoration(state.owner().value().id().asString())
                || !Boolean.TRUE.equals(state.get(state.<Boolean>getProperty("waterlogged")))) {
            return;
        }
        if (!BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, target.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block target = event.getClickedBlock();
        EquipmentSlot hand = event.getHand();
        ItemStack held = event.getItem();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || target == null || event.getInteractionPoint() == null
                || (hand != EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND) || held == null
                || held.getType() != Material.WATER_BUCKET || event.useItemInHand() == Event.Result.DENY
                || event.useInteractedBlock() == Event.Result.DENY || !player.isSneaking()
                || !Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(target)
                || player.getGameMode() == GameMode.SPECTATOR || !player.isValid() || player.isDead()) {
            return;
        }
        BukkitServerPlayer wrappedPlayer = BukkitAdaptor.adapt(player);
        if (wrappedPlayer == null || wrappedPlayer.isSimulatingInteraction()
                || !Items.id(held).equals("minecraft:water_bucket")) {
            return;
        }
        ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(target);
        if (ce == null || !wallDecoration(ce.owner().value().id().asString())
                || Boolean.TRUE.equals(ce.get(ce.<Boolean>getProperty("waterlogged")))) {
            return;
        }
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        if (!held.equals(player.getInventory().getItem(hand)) || player.hasCooldown(Material.WATER_BUCKET)) {
            return;
        }
        ItemStack input = held.clone();
        Location hit = event.getInteractionPoint().clone();
        BlockFace face = event.getBlockFace();
        UUID id = player.getUniqueId();
        if (!this.pending.add(id)) {
            return;
        }
        Object task = player.getScheduler().run(this.owner, ignored -> {
            try {
                if (stillTargeting(player, hand, input, target, hit, ce)) {
                    CompatBridge.get().blocks().commitWallBucket(player, hand, input, target, face, player.getLocation(), ce);
                }
            } finally {
                this.pending.remove(id);
            }
        }, () -> this.pending.remove(id));
        if (task == null) {
            this.pending.remove(id);
        }
    }

    private boolean stillTargeting(Player player, EquipmentSlot hand, ItemStack input, Block target, Location hit,
                                   ImmutableBlockState ce) {
        if (!this.owner.isEnabled() || !Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(target)
                || !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR
                || player.getWorld() != target.getWorld()
                || CraftEngineBlocks.getCustomBlockState(target) != ce
                || !input.equals(player.getInventory().getItem(hand))) {
            return false;
        }
        Attribute rangeAttr = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("block_interaction_range"));
        if (rangeAttr == null) {
            rangeAttr = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("player.block_interaction_range"));
        }
        AttributeInstance range = rangeAttr == null ? null : player.getAttribute(rangeAttr);
        double reach = (range == null ? 4.5 : range.getValue()) + 0.25;
        return player.getEyeLocation().distanceSquared(hit) <= reach * reach;
    }

    private static boolean wallDecoration(String id) {
        return id.equals(CoupletGroups.ID) || id.equals(BannerGroups.ID) || id.equals(FuBehavior.ID);
    }
}
