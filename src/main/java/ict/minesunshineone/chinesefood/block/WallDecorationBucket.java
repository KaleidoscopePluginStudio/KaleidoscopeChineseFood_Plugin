package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.chinesefood.block.behavior.FuBehavior;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.material.FluidsProxy;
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

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Dry wall-decoration placement and protection of the actual native water pickup cell. */
public final class WallDecorationBucket implements Listener {
    private final NativeBucket nativeBucket = new NativeBucket();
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
        var location = target.getLocation();
        if (!stillTargeting(player, hand, input, target, hit, ce)) return;
        var before = player.getLocation();
        var inHand = player.getInventory().getItem(hand);
        var wrappedPlayer = BukkitAdaptor.adapt(player);
        if (wrappedPlayer == null || wrappedPlayer.isSimulatingInteraction() || player.hasCooldown(inHand)) return;
        Object actor = wrappedPlayer.minecraftEntity();
        Object level = BukkitAdaptor.adapt(target.getWorld()).minecraftWorld();
        Object pos = LocationUtils.toBlockPos(target.getX(), target.getY(), target.getZ());
        Object state = BlockGetterProxy.INSTANCE.getBlockState(level, pos);
        Object block = BlockStateUtils.getBlockOwner(state);
        Object adjacent = LocationUtils.toBlockPos(target.getX() + face.getModX(), target.getY() + face.getModY(), target.getZ() + face.getModZ());
        Object direction = DirectionUtils.toNMSDirection(DirectionUtils.toDirection(face));
        Object nativeHeld = ItemStackUtils.wrap(inHand).minecraftItem();
        if (!nativeBucket.canPlace(block, actor, level, pos, state) ||
                !target.getWorld().getWorldBorder().isInside(location) ||
                !nativeBucket.permitted(actor, level, pos, adjacent, direction, nativeHeld) ||
                !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.PLACE, location) ||
                !unchanged(player, hand, input, target, before, ce, level, pos, state)) return;

        var bucket = new PlayerBucketEmptyEvent(player, target, target, face, Material.WATER_BUCKET, new ItemStack(Material.BUCKET), hand);
        if (!bucket.callEvent() || !unchanged(player, hand, input, target, before, ce, level, pos, state) ||
                !nativeBucket.canPlace(block, actor, level, pos, state)) return;

        ItemStack returned = bucket.getItemStack() == null ? ItemStack.empty() : bucket.getItemStack().clone();
        boolean evaporates = nativeBucket.evaporates(level, pos);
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
            if (!nativeBucket.place(block, level, pos, state)) return;
            var center = location.clone().add(.5, .5, .5);
            target.getWorld().playSound(center, Sound.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1, 1);
            target.getWorld().sendGameEvent(player, GameEvent.FLUID_PLACE, center.toVector());
        }
        nativeBucket.placed(actor, pos, nativeHeld);
        player.incrementStatistic(Statistic.USE_ITEM, Material.WATER_BUCKET);
        // Do not touch BucketItem's shared event-result field on concurrent Folia regions.
        if (player.getGameMode() != GameMode.CREATIVE || !returned.equals(new ItemStack(Material.BUCKET))) {
            var out = nativeBucket.filled(nativeHeld, actor, ItemStackUtils.wrap(returned).minecraftItem());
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
                                     ImmutableBlockState ce, Object level, Object pos, Object state) {
        return Bukkit.isOwnedByCurrentRegion(player) && Bukkit.isOwnedByCurrentRegion(target) && player.isValid() && !player.isDead() &&
                player.getGameMode() != GameMode.SPECTATOR && player.getWorld() == target.getWorld() && player.getLocation().equals(before) &&
                input.equals(player.getInventory().getItem(hand)) && CraftEngineBlocks.getCustomBlockState(target) == ce &&
                BlockGetterProxy.INSTANCE.getBlockState(level, pos) == state;
    }

    private static final class NativeBucket {
        final Class<?> container;
        final Method canPlace, place, mayInteract, mayUse, attributes, attributeValue, filled, placed;
        final Object waterState, waterEvaporates, placedTrigger;

        NativeBucket() {
            try {
                var level = Class.forName("net.minecraft.world.level.Level");
                var levelAccessor = Class.forName("net.minecraft.world.level.LevelAccessor");
                var getter = Class.forName("net.minecraft.world.level.BlockGetter");
                var pos = Class.forName("net.minecraft.core.BlockPos");
                var face = Class.forName("net.minecraft.core.Direction");
                var entity = Class.forName("net.minecraft.world.entity.Entity");
                var living = Class.forName("net.minecraft.world.entity.LivingEntity");
                var player = Class.forName("net.minecraft.world.entity.player.Player");
                var serverPlayer = Class.forName("net.minecraft.server.level.ServerPlayer");
                var state = Class.forName("net.minecraft.world.level.block.state.BlockState");
                var fluid = Class.forName("net.minecraft.world.level.material.Fluid");
                var fluidState = Class.forName("net.minecraft.world.level.material.FluidState");
                var stack = Class.forName("net.minecraft.world.item.ItemStack");
                container = Class.forName("net.minecraft.world.level.block.LiquidBlockContainer");
                canPlace = container.getMethod("canPlaceLiquid", living, getter, pos, state, fluid);
                place = container.getMethod("placeLiquid", levelAccessor, pos, state, fluidState);
                mayInteract = level.getMethod("mayInteract", entity, pos);
                mayUse = player.getMethod("mayUseItemAt", pos, face, stack);
                attributes = level.getMethod("environmentAttributes");
                var attribute = Class.forName("net.minecraft.world.attribute.EnvironmentAttributes").getField("WATER_EVAPORATES");
                waterEvaporates = attribute.get(null);
                attributeValue = attributes.getReturnType().getMethod("getValue", attribute.getType(), pos);
                var water = BlockStateUtils.blockDataToBlockState(Material.WATER.createBlockData());
                waterState = state.getMethod("getFluidState").invoke(water);
                filled = Class.forName("net.minecraft.world.item.ItemUtils").getMethod("createFilledResult", stack, player, stack);
                var trigger = Class.forName("net.minecraft.advancements.triggers.CriteriaTriggers").getField("PLACED_BLOCK");
                placedTrigger = trigger.get(null);
                placed = trigger.getType().getMethod("trigger", serverPlayer, pos, Class.forName("net.minecraft.world.item.ItemInstance"));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Wall decoration bucket bindings do not match the server", error);
            }
        }

        boolean canPlace(Object block, Object actor, Object level, Object pos, Object state) {
            return container.isInstance(block) && (boolean) call(canPlace, block, actor, level, pos, state, FluidsProxy.WATER);
        }
        boolean place(Object block, Object level, Object pos, Object state) { return (boolean) call(place, block, level, pos, state, waterState); }
        boolean permitted(Object actor, Object level, Object pos, Object adjacent, Object face, Object stack) {
            return (boolean) call(mayInteract, level, actor, pos) && (boolean) call(mayUse, actor, adjacent, face, stack);
        }
        boolean evaporates(Object level, Object pos) { return (boolean) call(attributeValue, call(attributes, level), waterEvaporates, pos); }
        Object filled(Object held, Object actor, Object result) { return call(filled, null, held, actor, result); }
        void placed(Object actor, Object pos, Object held) { call(placed, placedTrigger, actor, pos, held); }

        private static Object call(Method method, Object receiver, Object... args) {
            try { return method.invoke(receiver, args); }
            catch (ReflectiveOperationException error) { throw new IllegalStateException("Wall decoration bucket: " + method.getName(), error); }
        }
    }
}
