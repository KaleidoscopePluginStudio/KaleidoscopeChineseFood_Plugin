package ict.minesunshineone.chinesefood.entity;

import java.util.List;
import java.util.UUID;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.libraries.nbt.Tag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Cod;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Native cod owns schooling, movement, persistence and bucket/dispenser transactions. */
public final class YellowCroakers implements Listener {
    public static final String ID = "kaleidoscope_chinesefood:yellow_croaker";
    public static final NamespacedKey MARK = NamespacedKey.fromString(ID);

    private static final Key CROAKER_KEY = Key.of(ID);
    private static final Key BUCKET_KEY = Key.of(ID + "_bucket");
    private static final String BUCKET_ENTITY_DATA = "minecraft:bucket_entity_data";
    private static final String CUSTOM_NAME = "minecraft:custom_name";
    private static final String BUKKIT_VALUES = "BukkitValues";
    private static final long MAX_PENDING_NANOS = 100_000_000L;

    // Region-local handoff between PlayerBucketEmptyEvent / BlockDispenseEvent and the synchronous BUCKET spawn.
    private final ThreadLocal<PendingBucket> pending = new ThreadLocal<>();

    private record PendingBucket(
            UUID worldId,
            int targetX,
            int targetY,
            int targetZ,
            int clickedX,
            int clickedY,
            int clickedZ,
            long createdNanos) {
        boolean matches(Location location, long nowNanos) {
            if (nowNanos - this.createdNanos > MAX_PENDING_NANOS) {
                return false;
            }
            World world = location.getWorld();
            if (world == null || !world.getUID().equals(this.worldId)) {
                return false;
            }
            int x = location.getBlockX();
            int y = location.getBlockY();
            int z = location.getBlockZ();
            return near(x, y, z, this.targetX, this.targetY, this.targetZ)
                    || near(x, y, z, this.clickedX, this.clickedY, this.clickedZ);
        }

        private static boolean near(int x, int y, int z, int bx, int by, int bz) {
            return Math.abs(x - bx) <= 1 && Math.abs(y - by) <= 2 && Math.abs(z - bz) <= 1;
        }
    }

    public static boolean isYellow(Entity entity) {
        return entity instanceof Cod
                && entity.getPersistentDataContainer().getOrDefault(MARK, PersistentDataType.INTEGER, 0) == 1;
    }

    public static boolean isYellowBucket(ItemStack stack) {
        if (stack == null || stack.getType() != Material.COD_BUCKET || stack.getAmount() <= 0) {
            return false;
        }
        Item wrapped = ItemStackUtils.wrap(stack);
        if (BUCKET_KEY.equals(wrapped.id())) {
            return true;
        }
        Tag raw = wrapped.getComponentAsSparrowTag(BUCKET_ENTITY_DATA);
        if (raw instanceof CompoundTag compound) {
            CompoundTag values = compound.getCompound(BUKKIT_VALUES);
            return values != null && values.getInt(ID, 0) == 1;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void emptyBucket(PlayerBucketEmptyEvent event) {
        if (event.getBucket() != Material.COD_BUCKET) {
            return;
        }
        EquipmentSlot hand = event.getHand();
        ItemStack held = hand == null ? null : event.getPlayer().getInventory().getItem(hand);
        if (!isYellowBucket(held)) {
            this.pending.remove();
            return;
        }
        Block target = event.getBlock();
        Block clicked = event.getBlockClicked();
        this.pending.set(new PendingBucket(
                target.getWorld().getUID(),
                target.getX(),
                target.getY(),
                target.getZ(),
                clicked.getX(),
                clicked.getY(),
                clicked.getZ(),
                System.nanoTime()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dispenseBucket(BlockDispenseEvent event) {
        ItemStack item = event.getItem();
        if (item.getType() != Material.COD_BUCKET) {
            return;
        }
        if (!isYellowBucket(item)) {
            this.pending.remove();
            return;
        }
        Block source = event.getBlock();
        Block target = source.getBlockData() instanceof Directional directional
                ? source.getRelative(directional.getFacing())
                : source;
        this.pending.set(new PendingBucket(
                target.getWorld().getUID(),
                target.getX(),
                target.getY(),
                target.getZ(),
                source.getX(),
                source.getY(),
                source.getZ(),
                System.nanoTime()));
    }

    private static boolean isBucketSpawnReason(CreatureSpawnEvent.SpawnReason reason) {
        String name = reason.name();
        return "BUCKET".equals(name)
                || "SPAWNER_EGG".equals(name)
                || "DISPENSE_EGG".equals(name)
                || "DEFAULT".equals(name);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void spawnFromBucket(CreatureSpawnEvent event) {
        if (!isBucketSpawnReason(event.getSpawnReason())
                || !(event.getEntity() instanceof Cod cod)) {
            return;
        }
        PendingBucket context = this.pending.get();
        if (context == null) {
            return;
        }
        this.pending.remove();
        if (context.matches(event.getLocation(), System.nanoTime())) {
            cod.getPersistentDataContainer().set(MARK, PersistentDataType.INTEGER, 1);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void capture(PlayerBucketFishEvent event) {
        if (!isYellow(event.getEntity())) {
            return;
        }
        if (!Bukkit.isOwnedByCurrentRegion(event.getPlayer())
                || !Bukkit.isOwnedByCurrentRegion(event.getEntity())) {
            event.setCancelled(true);
            return;
        }
        Item result = Item.byId(BUCKET_KEY);
        if (result == null || result.isEmpty()) {
            event.setCancelled(true);
            return;
        }
        Item nativeBucket = ItemStackUtils.wrap(event.getEntityBucket());
        Tag rawData = nativeBucket.getComponentAsSparrowTag(BUCKET_ENTITY_DATA);
        CompoundTag bucketData = rawData instanceof CompoundTag compound ? compound : new CompoundTag();
        CompoundTag bukkitValues = bucketData.getCompound(BUKKIT_VALUES);
        if (bukkitValues == null) {
            bukkitValues = new CompoundTag();
            bucketData.put(BUKKIT_VALUES, bukkitValues);
        }
        bukkitValues.putInt(ID, 1);
        result.setSparrowTagComponent(BUCKET_ENTITY_DATA, bucketData);
        if (nativeBucket.hasComponent(CUSTOM_NAME)) {
            result.setExactComponent(CUSTOM_NAME, nativeBucket.getExactComponent(CUSTOM_NAME));
        }
        ItemStack replacement = ItemStackUtils.getBukkitStack(result);
        ItemStack output = event.getEntityBucket();
        output.setType(replacement.getType());
        output.setItemMeta(replacement.getItemMeta());
        output.setAmount(1);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void death(EntityDeathEvent event) {
        if (!isYellow(event.getEntity())) {
            return;
        }
        Item result = Item.byId(CROAKER_KEY);
        if (result == null || result.isEmpty()) {
            return;
        }
        // Retain vanilla cooked cod when killed by fire (no cooked yellow croaker item exists), and keep bone-meal / other drops.
        List<ItemStack> drops = event.getDrops();
        for (int i = 0; i < drops.size(); i++) {
            ItemStack drop = drops.get(i);
            if (drop.getType() == Material.COD && !drop.hasItemMeta()) {
                drops.set(i, ItemStackUtils.getBukkitStack(result.copyWithCount(drop.getAmount())));
            }
        }
    }
}
