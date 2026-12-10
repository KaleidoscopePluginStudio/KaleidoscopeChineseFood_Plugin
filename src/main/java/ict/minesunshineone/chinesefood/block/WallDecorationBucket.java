package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.chinesefood.block.behavior.FuBehavior;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Dry wall-decoration placement and protection of the actual native water pickup cell. */
public final class WallDecorationBucket implements Listener {
    private static final FluidState WATER_STATE = ((BlockState) BlockStateUtils.blockDataToBlockState(Material.WATER.createBlockData())).getFluidState();
    private final Plugin owner;
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    public WallDecorationBucket(Plugin owner) { this.owner = Objects.requireNonNull(owner); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrain(PlayerBucketFillEvent event) {
        Player player = event.getPlayer();
        Block target = event.getBlock();
        if (event.getBucket() != Material.BUCKET || target.getWorld() != player.getWorld() ||
                !Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(target)) return;
        ImmutableBlockState state = CraftEngineBlocks.getCustomBlockState(target);
        if (state == null || state.isEmpty() || !wallDecoration(state.owner().value().id().asString()) ||
                !Boolean.TRUE.equals(state.get(state.<Boolean>getProperty("waterlogged")))) return;
        // The vanilla fill packet can report the wall face. Providers that protect clicked.relative(face)
        // see the air in front of the wall, not the native BucketPickup source in event.getBlock().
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
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || target == null || event.getInteractionPoint() == null ||
                (hand != EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND) || held == null ||
                held.getType() != Material.WATER_BUCKET || event.useItemInHand() == Event.Result.DENY ||
                event.useInteractedBlock() == Event.Result.DENY || !player.isSneaking() ||
                !Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(target) ||
                player.getGameMode() == GameMode.SPECTATOR || !player.isValid() || player.isDead()) return;
        var wrappedPlayer = BukkitAdaptor.adapt(player);
        if (wrappedPlayer == null || wrappedPlayer.isSimulatingInteraction() ||
                !SourceItems.id(held).equals("minecraft:water_bucket")) return;
        ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(target);
        if (ce == null || !wallDecoration(ce.owner().value().id().asString()) ||
                Boolean.TRUE.equals(ce.get(ce.<Boolean>getProperty("waterlogged")))) return;

        // Once this dry decoration owns the use, never fall through and pour into its neighbor.
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        if (!held.equals(player.getInventory().getItem(hand)) || player.hasCooldown(held)) return;
        var input = held.clone();
        var hit = event.getInteractionPoint().clone();
        var face = event.getBlockFace();
        var id = player.getUniqueId();
        if (!pending.add(id)) return;
        // 26.3 may follow UseItemOn with UseItem from one click. Leave the original
        // water stack in place until the denial cache has absorbed that packet pair.
        var task = player.getScheduler().run(owner, ignored -> {
            try { commit(player, hand, input, target, face, hit, ce); }
            finally { pending.remove(id); }
        }, () -> pending.remove(id));
        if (task == null) pending.remove(id);
    }

    private void commit(Player player, EquipmentSlot hand, ItemStack input, Block target, BlockFace face,
                        Location hit, ImmutableBlockState ce) {
        Location location = target.getLocation();
        if (!stillTargeting(player, hand, input, target, hit, ce)) return;
        Location before = player.getLocation();
        ItemStack inHand = player.getInventory().getItem(hand);
        var wrappedPlayer = BukkitAdaptor.adapt(player);
        if (wrappedPlayer == null || wrappedPlayer.isSimulatingInteraction() || player.hasCooldown(inHand)) return;
        ServerPlayer actor = (ServerPlayer) wrappedPlayer.minecraftEntity();
        Level level = (Level) BukkitAdaptor.adapt(target.getWorld()).minecraftWorld();
        BlockPos pos = (BlockPos) LocationUtils.toBlockPos(target.getX(), target.getY(), target.getZ());
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LiquidBlockContainer container)) return;
        BlockPos adjacent = new BlockPos(target.getX() + face.getModX(), target.getY() + face.getModY(), target.getZ() + face.getModZ());
        Direction direction = (Direction) DirectionUtils.toNMSDirection(DirectionUtils.toDirection(face));
        net.minecraft.world.item.ItemStack nativeHeld = (net.minecraft.world.item.ItemStack) ItemStackUtils.wrap(inHand).minecraftItem();
        if (!container.canPlaceLiquid(actor, level, pos, state, Fluids.WATER) ||
                !target.getWorld().getWorldBorder().isInside(location) ||
                !level.mayInteract(actor, pos) ||
                !actor.mayUseItemAt(adjacent, direction, nativeHeld) ||
                !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.PLACE, location) ||
                !unchanged(player, hand, input, target, before, ce, level, pos, state)) return;

        var bucket = new PlayerBucketEmptyEvent(player, target, target, face, Material.WATER_BUCKET, new ItemStack(Material.BUCKET), hand);
        if (!bucket.callEvent() || !unchanged(player, hand, input, target, before, ce, level, pos, state) ||
                !container.canPlaceLiquid(actor, level, pos, state, Fluids.WATER)) return;

        ItemStack returned = bucket.getItemStack() == null ? ItemStack.empty() : bucket.getItemStack().clone();
        boolean evaporates = level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos);
        if (evaporates) {
            var random = ThreadLocalRandom.current();
            var world = target.getWorld();
            world.playSound(location.clone().add(.5, .5, .5), Sound.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS,
                    .5f, 2.6f + (random.nextFloat() - random.nextFloat()) * .8f);
            // The original produces eight independent positions inside the block, not a Gaussian cloud.
            // A zero-count packet denotes a single exact particle; zero offsets give zero velocity.
            for (int i = 0; i < 8; i++) {
                world.spawnParticle(Particle.LARGE_SMOKE,
                        location.clone().add(random.nextDouble(), random.nextDouble(), random.nextDouble()),
                        0, 0, 0, 0, 0);
            }
        } else {
            if (!container.placeLiquid(level, pos, state, WATER_STATE)) return;
            var center = location.clone().add(.5, .5, .5);
            target.getWorld().playSound(center, Sound.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1, 1);
            target.getWorld().sendGameEvent(player, GameEvent.FLUID_PLACE, center.toVector());
        }
        CriteriaTriggers.PLACED_BLOCK.trigger(actor, pos, nativeHeld);
        player.incrementStatistic(Statistic.USE_ITEM, Material.WATER_BUCKET);
        // Do not touch BucketItem's shared event-result field on concurrent Folia regions.
        if (player.getGameMode() != GameMode.CREATIVE || !returned.equals(new ItemStack(Material.BUCKET))) {
            net.minecraft.world.item.ItemStack out = ItemUtils.createFilledResult(nativeHeld, actor, (net.minecraft.world.item.ItemStack) ItemStackUtils.wrap(returned).minecraftItem());
            player.getInventory().setItem(hand, ItemStackUtils.asCraftMirror(out));
        }
    }

    private boolean stillTargeting(Player player, EquipmentSlot hand, ItemStack input, Block target, Location hit,
                                   ImmutableBlockState ce) {
        if (!owner.isEnabled() || !Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(target) ||
                !player.isValid() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR || player.getWorld() != target.getWorld() ||
                CraftEngineBlocks.getCustomBlockState(target) != ce || !input.equals(player.getInventory().getItem(hand))) return false;
        var range = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        if (range == null) return false;
        double reach = range.getValue() + .25;
        return player.getEyeLocation().distanceSquared(hit) <= reach * reach;
    }

    private static boolean wallDecoration(String id) {
        return id.equals(CoupletGroups.ID) || id.equals(BannerGroups.ID) || id.equals(FuBehavior.ID);
    }

    private static boolean unchanged(Player player, EquipmentSlot hand, ItemStack input, Block target, Location before,
                                     ImmutableBlockState ce, Level level, BlockPos pos, BlockState state) {
        return Bukkit.isOwnedByCurrentRegion(player) && Bukkit.isOwnedByCurrentRegion(target) && player.isValid() && !player.isDead() &&
                player.getGameMode() != GameMode.SPECTATOR && player.getWorld() == target.getWorld() && player.getLocation().equals(before) &&
                input.equals(player.getInventory().getItem(hand)) && CraftEngineBlocks.getCustomBlockState(target) == ce &&
                level.getBlockState(pos) == state;
    }
}
