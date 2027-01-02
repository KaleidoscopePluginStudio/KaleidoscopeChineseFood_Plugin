package ict.minesunshineone.chinesefood.block.entity;

import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.compat.ItemCompat;
import net.momirealms.craftengine.proxy.minecraft.world.item.ItemStackProxy;
import ict.minesunshineone.chinesefood.block.BowlContainers;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.bukkit.world.BukkitContainer;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.entity.tick.SleepingBlockEntityTicker;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.*;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.inventory.CraftInventoryProxy;
import net.momirealms.craftengine.proxy.minecraft.world.ContainerProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;
import java.util.function.Consumer;
import static ict.minesunshineone.chinesefood.block.entity.BowlStackView.CAPACITY;

public final class BowlStackController extends BlockEntityController implements InventoryHolder {
    private static final int[] SLOTS_SINGLE = {0};
    private static final int[] SLOTS_EMPTY = new int[0];
    private final KaleidoscopeChineseFoodPlugin plugin;
    private final BowlPullClock clock = new BowlPullClock();
    private final Object container;
    private final Inventory inventory;
    private final ItemDisplaySlots display;
    private BowlStackView shown;
    private Item bowls = Item.empty();
    private boolean removed, unloaded, suppressDrops, pulling, dirty = true;
    private final SleepingBlockEntityTicker<BowlStackController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, state, controller) -> controller.tick());
    private int lastSignal = -1;
    private long dropRevision;
    public BowlStackController(BlockEntity entity, KaleidoscopeChineseFoodPlugin plugin) {
        super(entity); this.plugin = plugin;
        container = CraftEngine.instance().platform().createContainer(new RackInventory());
        inventory = CraftInventoryProxy.INSTANCE.newInstance(container);
        // Old packs own the full model through their count variants. Never overlay another rack.
        display = entity.blockState.getProperty("bowl_count") == null
                ? new ItemDisplaySlots(plugin, entity.pos, 1, 0) : null;
    }
    private org.bukkit.World world() { return (org.bukkit.World) blockEntity.world.world().platformWorld(); }
    public Location location() { return new Location(world(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z()); }
    private boolean owned() { return plugin.isEnabled() && !removed && !unloaded && blockEntity.world != null && Bukkit.isOwnedByCurrentRegion(world(), blockEntity.pos.x() >> 4, blockEntity.pos.z() >> 4); }
    private ItemStack stack() { return (ItemStack) bowls.platformItem(); }
    private static final class VanillaBowl {
        static final Object TYPE = ItemStackProxy.INSTANCE.getItem(ItemCompat.asNMSCopy(new ItemStack(Material.BOWL)));
    }
    private static boolean bowl(ItemStack item) {
        return item.getType() == Material.BOWL && !item.isEmpty() && Items.id(item).equals("minecraft:bowl");
    }
    private boolean accepts(ItemStack item) {
        return bowl(item) && bowls.count() < Math.min(CAPACITY, item.getMaxStackSize()) && (bowls.isEmpty() || stack().isSimilar(item));
    }
    private void changed() { ticker.wakeUp(); dirty = true; blockEntity.world.blockEntityChanged(blockEntity.pos); }
    public Object container() { return owned() ? container : null; }
    public int signal() { return owned() ? BowlStackView.signal(bowls.count()) : 0; }
    public ItemStack snapshotBowl() { return owned() && !this.bowls.isEmpty() ? stack().clone() : ItemStack.empty(); }
    @Override public Inventory getInventory() { return inventory; }
    public void belowChanged() { if (owned()) { clock.belowChanged(); changed(); } }
    public boolean interact(Player player) {
        if (!owned()) return false;
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.isEmpty() && player.isSneaking()) {
            var state = blockEntity.blockState; var property = state.<Boolean>getProperty("is_wooden");
            state(state.with(property, !state.get(property, false)));
            sync();
            world().playSound(location(), Sound.ENTITY_ITEM_FRAME_ROTATE_ITEM, 1, 1); return true;
        }
        if (accepts(held)) {
            if (bowls.isEmpty()) bowls = ItemStackUtils.wrap(held.asOne()); else bowls.grow(1);
            if (player.getGameMode() != GameMode.CREATIVE) held.subtract(1);
            changed(); sync(); world().playSound(location(), Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 1, 1); return true;
        }
        if (held.isEmpty() && !bowls.isEmpty()) {
            ItemStack give = stack().asOne(); bowls.shrink(1); changed(); sync();
            player.getInventory().addItem(give).values().forEach(left -> world().dropItem(player.getLocation(), left));
            world().playSound(location(), Sound.ENTITY_ITEM_FRAME_REMOVE_ITEM, .8f, 1); return true;
        }
        return false;
    }
    private void state(ImmutableBlockState next) {
        if (next == blockEntity.blockState) return;
        if (!CraftEngineBlocks.place(location(), next, false)) throw new IllegalStateException("Could not update bowl rack state");
        blockEntity.setBlockState(next); changed();
    }
    private void sync() {
        if (!dirty) return;
        state(BowlStackView.withInventoryCount(blockEntity.blockState, bowls.count()));
        dirty = false;
        int signal = signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            LevelProxy.INSTANCE.updateNeighbourForOutputSignal(blockEntity.world.world().minecraftWorld(), LocationUtils.toBlockPos(blockEntity.pos), BlockStateUtils.getBlockOwner(blockEntity.blockState.customBlockState().minecraftState()));
        }
        if (display != null && owned()) {
            try {
                render(blockEntity.blockState);
            } catch (RuntimeException failure) {
                // A failed preview must not interrupt delivery of a bowl already removed from the slot.
                shown = null;
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Cannot render bowl rack at " + location(), failure);
            }
        }
    }

    private void render(ImmutableBlockState state) {
        if (state.hasConstantBlockEntityRenderer()) {
            // Respect an explicitly authored renderer even on a count-free custom variant.
            if (shown != null) display.publish(List.of());
            shown = null;
            return;
        }
        var view = BowlStackView.from(state, bowls.count());
        if (view.equals(shown)) return;
        Item model = Item.byId(Key.of(view.model()));
        if (model == null || model.isEmpty()) {
            display.publish(List.of());
            shown = null;
            return;
        }
        var appearance = new ItemDisplaySlots.Appearance(model, new Vector3f(1),
                new Quaternionf().rotationY(view.rotationY()), (byte) 0, -1);
        display.publish(List.of(new ItemDisplaySlots.Draw(appearance, new Vector3f())));
        shown = view;
    }

    public void tick() {
        if (!owned() || this.pulling) return;
        if (this.bowls.count() < CAPACITY && this.clock.due()) {
            var lookup = this.plugin.bowlContainers().below(this.blockEntity.world, this.blockEntity.pos);
            if (lookup.source() != null) pull(lookup.source()); else if (!lookup.retry()) this.clock.noContainer();
        }
        sync();
        if (!dirty && (bowls.count() >= CAPACITY || !clock.isChecking())) ticker.sleep();
    }
    private void pull(BowlContainers.Source source) {
        if (bowls.count() >= CAPACITY) return;
        var access = plugin.bowlContainers(); Object from = source.container();
        pulling = true;
        try {
            int[] sided = access.sidedSlots(from);
            int size = ContainerProxy.INSTANCE.getContainerSize(from);
            int limit = sided == null ? size : sided.length;
            for (int i = 0; i < limit; i++) {
                int slot = sided == null ? i : sided[i];
                if (slot < 0 || slot >= size) continue;
                Object raw = ContainerProxy.INSTANCE.getItem(from, slot);
                // A vanilla carrier is only a prefilter; still check custom IDs and components below.
                if (raw == null || ItemStackProxy.INSTANCE.getItem(raw) != VanillaBowl.TYPE) continue;
                ItemStack mirror = ItemStackUtils.asCraftMirror(raw);
                if (!accepts(mirror) || !access.canTake(container, from, raw, slot)) continue;
                ItemStack original = mirror.clone();
                ItemStack previous = stack().clone();
                InventoryMoveItemEvent event = new InventoryMoveItemEvent(access.inventory(from), original.asOne(), inventory, false);
                if (!event.callEvent()) return;
                ItemStack give = event.getItem().clone();
                if (!owned() || give.getAmount() != 1 || !accepts(give) || !previous.equals(stack()) || !access.valid(source)
                        || !original.equals(ItemStackUtils.asCraftMirror(ContainerProxy.INSTANCE.getItem(from, slot)))) return;
                if (!access.canTake(container, from, ContainerProxy.INSTANCE.getItem(from, slot), slot)) return;
                ItemStack taken = ItemStackUtils.asCraftMirror(ContainerProxy.INSTANCE.removeItem(from, slot, 1));
                if (taken.isEmpty()) return;
                if (taken.getAmount() != 1 || !taken.isSimilar(original)) {
                    // A nonconforming source must not destroy the items it returned or create the requested bowl.
                    world().dropItem(location().add(.5, .5, .5), taken); return;
                }
                if (bowls.isEmpty()) bowls = ItemStackUtils.wrap(give); else bowls.grow(1);
                changed(); ContainerProxy.INSTANCE.setChanged(from); return;
            }
        } finally { pulling = false; }
    }
    @Override public boolean hasElement() { return display != null; }
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer) {
        if (display != null) consumer.accept(display);
    }
    @Override public void onLoad() {
        unloaded = false;
        ticker.wakeUp();
        dirty = true;
        if (display != null) {
            display.activate();
            // Only retire a stale constant at this exact rack, never a custom renderer or its inventory.
            if (owned() && !blockEntity.blockState.hasConstantBlockEntityRenderer()) {
                var chunk = blockEntity.world.getChunkAtIfLoaded(blockEntity.pos);
                if (chunk != null && chunk.getBlockEntity(blockEntity.pos, false) == blockEntity
                        && chunk.hasConstantBlockEntityRenderer(blockEntity.pos)) {
                    chunk.removeConstantBlockEntityRenderer(blockEntity.pos);
                    chunk.setUnsaved(true);
                }
            }
        }
        sync();
    }
    @Override public void onUnload() {
        unloaded = true;
        if (display != null) {
            display.deactivate();
            display.publish(List.of());
            shown = null;
        }
    }
    @Override public void preBlockStateChange(ImmutableBlockState state) { ticker.wakeUp(); dirty = true; }
    public void drops(boolean allowed) {
        suppressDrops = !allowed; long revision = ++dropRevision;
        Bukkit.getRegionScheduler().run(plugin, location(), task -> { if (!removed && revision == dropRevision) suppressDrops = false; });
    }
    @Override public void onRemove() {
        if (removed) return; removed = true;
        try {
            ItemStack contents = stack().clone(); bowls = Item.empty();
            if (!suppressDrops && !contents.isEmpty() && net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(world())) {
                world().dropItem(location().add(.5, .5, .5), contents);
            }
        } finally {
            if (display != null) display.deactivate();
        }
    }
    @Override public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(ticker);
    }
    @Override public void saveCustomData(CompoundTag tag) {
        var data = new CompoundTag(); data.putInt("version", 1); data.putInt("cooldown", clock.remaining());
        if (!bowls.isEmpty()) data.putString("bowls", net.kaleidoscope.lib.item.Items.encodeBytes(stack()));
        tag.put(ChineseFoodIds.BOWL_STACK, data);
    }
    @Override public void loadCustomData(CompoundTag tag) {
        var data = tag.getCompound(ChineseFoodIds.BOWL_STACK); if (data == null) return;
        if (data.getInt("version", 1) != 1) throw new IllegalArgumentException("Unsupported bowl rack inventory version");
        String encoded = data.getString("bowls", "");
        ItemStack loaded = encoded.isEmpty() ? ItemStack.empty() : net.kaleidoscope.lib.item.Items.decodeBytes(encoded, 2_800_000);
        if (!loaded.isEmpty() && (!bowl(loaded) || loaded.getAmount() > Math.min(CAPACITY, loaded.getMaxStackSize()))) throw new IllegalArgumentException("Invalid saved bowl rack stack");
        clock.restore(data.getInt("cooldown", 0)); bowls = ItemStackUtils.wrap(loaded); dirty = true;
    }
    private final class RackInventory implements BukkitContainer, WorldlyContainer {
        private boolean valid(int slot) { return slot == 0 && owned(); }
        @Override public int containerSize() { return 1; }
        @Override public boolean isEmpty() { return !owned() || bowls.isEmpty(); }
        @Override public Item getItem(int slot) { return valid(slot) ? bowls : Item.empty(); }
        @Override public Item removeItem(int slot, int amount) {
            if (!valid(slot) || amount <= 0 || bowls.isEmpty()) return Item.empty();
            int count = Math.min(amount, bowls.count()); Item result = bowls.copyWithCount(count); bowls.shrink(count); changed(); return result;
        }
        @Override public Item removeItemNoUpdate(int slot) { return removeItem(slot, CAPACITY); }
        @Override public void setItem(int slot, Item item) {
            if (!valid(slot)) return;
            if (item == null || item.isEmpty()) {
                bowls = Item.empty();
                changed();
                return;
            }
            ItemStack bukkit = (ItemStack) item.platformItem();
            if (!bowl(bukkit)) return;
            int limit = Math.min(CAPACITY, Math.max(1, item.maxStackSize()));
            if (item.count() > limit) {
                int overflow = item.count() - limit;
                ItemStack extra = bukkit.asQuantity(overflow);
                bowls = item.copyWithCount(limit);
                changed();
                world().dropItem(location().add(0.5, 0.5, 0.5), extra);
                return;
            }
            bowls = item; changed();
        }
        @Override public int maxStackSize() { return CAPACITY; }
        @Override public void setChanged() { if (owned()) changed(); }
        @Override public boolean stillValid(net.momirealms.craftengine.core.entity.player.Player player) { return owned() && blockEntity.isValid(); }
        @Override public void clearContent() { if (owned()) { bowls = Item.empty(); changed(); } }
        @Override public List<Item> contents() { return List.of(getItem(0)); }
        @Override public void setMaxStackSize(int size) { }
        @Override public WorldPosition position() { return blockEntity.world == null ? null : new WorldPosition(blockEntity.world.world(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z()); }
        @Override public int[] getSlotsForFace(Direction direction) { return owned() ? SLOTS_SINGLE : SLOTS_EMPTY; }
        @Override public boolean canPlaceItem(int slot, Item item) { return valid(slot) && accepts((ItemStack) item.platformItem()); }
        @Override public boolean canPlaceItemThroughFace(int slot, Item item, Direction direction) { return canPlaceItem(slot, item); }
        @Override public boolean canTakeItemThroughFace(int slot, Item item, Direction direction) { return valid(slot); }
        @Override public void onOpen(HumanEntity player) { }
        @Override public void onClose(HumanEntity player) { }
        @Override public List<HumanEntity> getViewers() { return List.of(); }
        @Override public InventoryHolder getOwner() { return BowlStackController.this; }
    }
}
