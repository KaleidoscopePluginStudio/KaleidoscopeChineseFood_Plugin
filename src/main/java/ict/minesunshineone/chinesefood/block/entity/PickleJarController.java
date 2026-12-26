package ict.minesunshineone.chinesefood.block.entity;

import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.item.Items;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import ict.minesunshineone.chinesefood.recipe.PickleJarRecipe;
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
import net.momirealms.craftengine.core.world.*;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.inventory.CraftInventoryProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;

public final class PickleJarController extends BlockEntityController {
    private static final float DISPLAY_VIEW_RANGE = 0.4f;
    private static final int[] SLOTS_ALL = {0, 1, 2, 3};
    private static final int[] SLOTS_EMPTY = new int[0];
    private final KaleidoscopeChineseFoodPlugin plugin;
    private final SleepingBlockEntityTicker<PickleJarController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, block, controller) -> controller.tick());
    private final ItemStack[] stacks = {ItemStack.empty(), ItemStack.empty(), ItemStack.empty(), ItemStack.empty()};
    private final ItemDisplaySlots display;
    private final Object container;
    private final Inventory inventory;
    private int progress, maximum, lastSignal = -1;
    private long recipeRevision = -1;
    private long suppressRevision;
    private boolean dirty = true, recipeDirty = true, removed, unloaded, suppressDrops;
    private boolean open, fermenting, done;
    private boolean outputUnavailable;
    public PickleJarController(BlockEntity entity, KaleidoscopeChineseFoodPlugin plugin) {
        super(entity); this.plugin = plugin;
        display = ItemDisplaySlots.builder(plugin, entity.pos, PickleContents.MAX_PIECES)
                .viewRange(DISPLAY_VIEW_RANGE)
                .cullingBounds(1.0f, 1.0f)
                .build();
        syncStateFlags(entity.blockState);
        container = CraftEngine.instance().platform().createContainer(new JarInventory());
        inventory = CraftInventoryProxy.INSTANCE.newInstance(container);
    }
    private org.bukkit.World world() { return (org.bukkit.World) blockEntity.world.world().platformWorld(); }
    private Location location() { return new Location(world(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z()); }
    private static boolean flag(ImmutableBlockState state, String name) { return state.get(state.<Boolean>getProperty(name), false); }
    private void syncStateFlags(ImmutableBlockState state) {
        if (state == null || state.isEmpty()) return;
        this.open = flag(state, "open");
    }
    private boolean owned() { return plugin.isEnabled() && !removed && !unloaded && blockEntity.world != null && Bukkit.isOwnedByCurrentRegion(world(), blockEntity.pos.x() >> 4, blockEntity.pos.z() >> 4); }
    public boolean open() { return this.open; }
    public boolean fermenting() { return this.fermenting; }
    public boolean done() { return this.done; }
    public int progress() { return this.progress; }
    public int maximum() { return this.maximum; }
    public List<ItemStack> snapshotItems() {
        if (!owned()) return List.of();
        List<ItemStack> result = new ArrayList<>(4);
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty()) result.add(stack.clone());
        }
        return result;
    }
    public int signal() { int count = 0; for (var stack : stacks) if (!stack.isEmpty()) count++; return count; }
    public Object container() { return owned() && !this.fermenting ? container : null; }
    private void changed() { dirty = recipeDirty = true; this.ticker.wakeUp(); if (blockEntity.world != null) blockEntity.world.blockEntityChanged(blockEntity.pos); }
    public void wakeUp() { this.ticker.wakeUp(); }
    private void inventoryChanged() { changed(); if (!this.open && !this.fermenting) start(); }
    private void flags(boolean open, boolean fermenting, boolean done) {
        var old = blockEntity.blockState;
        var next = old.with(old.<Boolean>getProperty("open"), open);
        if (next != old) {
            if (!CraftEngineBlocks.place(location(), next, false)) throw new IllegalStateException("Could not update pickle jar block state");
            blockEntity.setBlockState(next);
        }
        this.open = open;
        this.fermenting = fermenting;
        this.done = done;
        changed();
    }
    private PickleJarRecipe recipe() {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && stack.getAmount() != 4) return null;
        }
        List<PickleJarRecipe.Stack> inputs = new ArrayList<>(4);
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) inputs.add(new PickleJarRecipe.Stack(Items.id(stack), 4));
        }
        return plugin.pickles().match(inputs);
    }
    private boolean start() {
        var recipe = recipe(); if (recipe == null) return false;
        progress = 0; maximum = recipe.ticks(); flags(false, true, false); return true;
    }
    public boolean interact(Player player) {
        if (!owned()) return false;
        if (fermenting()) {
            player.sendActionBar(net.kyori.adventure.text.Component.translatable("message.kaleidoscope_chinesefood.fermenting_remaining", net.kyori.adventure.text.Component.text(Math.max(0, maximum - progress) / 20)));
            return true;
        }
        if (player.isSneaking()) {
            boolean wasOpen = this.open;
            if (wasOpen) {
                if (start()) player.sendActionBar(net.kyori.adventure.text.Component.translatable("message.kaleidoscope_chinesefood.start_fermenting"));
                else { progress = maximum = 0; flags(false, false, false); }
            } else { progress = maximum = 0; flags(true, false, false); }
            world().playSound(location(), wasOpen ? Sound.BLOCK_BARREL_CLOSE : Sound.BLOCK_BARREL_OPEN, 1, 1); return true;
        }
        if (!this.open) return false;
        ItemStack held = player.getInventory().getItemInMainHand();
        boolean empty = held.isEmpty();
        boolean acted = false;
        if (empty) {
            for (int slot = 3; slot >= 0; slot--) if (!stacks[slot].isEmpty()) {
                ItemStack give = stacks[slot]; stacks[slot] = ItemStack.empty(); changed();
                player.getInventory().addItem(give).values().forEach(left -> world().dropItem(player.getLocation(), left));
                acted = true;
                break;
            }
        } else {
            int maxSlot = Math.min(4, Math.max(1, held.getMaxStackSize()));
            int inserted = 0;
            for (int slot = 0; slot < 4 && inserted < maxSlot; slot++) {
                if (stacks[slot].isEmpty() || !stacks[slot].isSimilar(held)) continue;
                int count = Math.min(Math.min(held.getAmount() - inserted, maxSlot - inserted), maxSlot - stacks[slot].getAmount());
                if (count > 0) { stacks[slot].add(count); inserted += count; }
            }
            if (inserted == 0) for (int slot = 0; slot < 4; slot++) if (stacks[slot].isEmpty()) {
                inserted = Math.min(held.getAmount(), maxSlot); stacks[slot] = held.asQuantity(inserted); break;
            }
            if (inserted > 0) {
                if (player.getGameMode() != GameMode.CREATIVE) held.subtract(inserted);
                changed();
                acted = true;
            }
        }
        if (acted) {
            world().playSound(location(), empty ? Sound.ENTITY_ITEM_FRAME_REMOVE_ITEM : Sound.ENTITY_ITEM_FRAME_ADD_ITEM, .8f, 1.1f);
        }
        return true;
    }
    public void tick() {
        long currentRevision = this.plugin.pickles().version();
        boolean needsRecipeCheck = !this.open && (this.recipeDirty || this.recipeRevision != currentRevision);
        if (!this.dirty && (!this.fermenting || this.outputUnavailable) && !needsRecipeCheck) {
            this.ticker.sleep();
            return;
        }
        if (!owned()) return;
        if (!this.open && this.fermenting) {
            if (needsRecipeCheck) {
                recipeDirty = false;
                recipeRevision = currentRevision;
                outputUnavailable = false;
                if (recipe() == null) {
                    // No input is consumed until finish. Unlock the original stacks on opt-out.
                    progress = maximum = 0;
                    flags(false, false, false);
                    render();
                    this.ticker.sleep();
                    return;
                }
            }
            if (!this.outputUnavailable) {
                progress++;
                if (progress >= maximum) finish();
                else if (progress % 20 == 0) blockEntity.world.blockEntityChanged(blockEntity.pos);
            }
        } else if (needsRecipeCheck) {
            recipeDirty = false; recipeRevision = currentRevision;
            outputUnavailable = false;
            start();
        }
        render();
        if (!this.dirty && (!this.fermenting || this.outputUnavailable)
                && (this.open || (!this.recipeDirty && this.recipeRevision == this.plugin.pickles().version()))) {
            this.ticker.sleep();
        }
    }
    private void finish() {
        // Resolve again as upstream does; prepare every output before deleting any ingredient.
        var recipe = recipe();
        if (recipe == null) { progress = maximum = 0; flags(false, false, false); return; }
        ItemStack base = Items.create(recipe.result(), 1);
        if (base == null) {
            progress = maximum;
            if (!outputUnavailable) plugin.getLogger().warning("Pickle jar output is unavailable: " + recipe.result() + " at " + blockEntity.pos + "; preserving all ingredients");
            outputUnavailable = true; return;
        }
        outputUnavailable = false;
        ItemStack[] prepared = {ItemStack.empty(), ItemStack.empty(), ItemStack.empty(), ItemStack.empty()};
        int perSlot = Math.min(4, Math.max(1, base.getMaxStackSize()));
        int remaining = recipe.totalOutput();
        for (int slot = 0; slot < 4 && remaining > 0; slot++) {
            int count = Math.min(perSlot, remaining);
            prepared[slot] = base.asQuantity(count);
            remaining -= count;
        }
        if (recipe() != recipe) { progress = maximum = 0; flags(false, false, false); return; }
        System.arraycopy(prepared, 0, stacks, 0, 4);
        while (remaining > 0) {
            int dropCount = Math.min(Math.max(1, base.getMaxStackSize()), remaining);
            world().dropItem(location().add(0.5, 0.5, 0.5), base.asQuantity(dropCount));
            remaining -= dropCount;
        }
        progress = maximum = 0; flags(false, false, true);
        // A configured output can itself be a complete next recipe, just like the original callback.
        start();
    }
    private void render() {
        if (!dirty) return;
        int[] counts = new int[PickleContents.SLOTS];
        for (int slot = 0; slot < PickleContents.SLOTS; slot++) {
            counts[slot] = stacks[slot].isEmpty() ? 0 : stacks[slot].getAmount();
        }
        var frame = new ArrayList<ItemDisplaySlots.Draw>(PickleContents.MAX_PIECES);
        for (var piece : PickleContents.layout(blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z(), counts)) {
            var rotation = new Quaternionf().rotateY((float) Math.toRadians(piece.rotation())).rotateX((float) Math.PI / 2);
            frame.add(new ItemDisplaySlots.Draw(new ItemDisplaySlots.Appearance(ItemStackUtils.wrap(stacks[piece.slot()].asOne()), new Vector3f(piece.scale()), rotation, (byte) 8, -1),
                    new Vector3f(piece.x(), piece.y() - .5f, piece.z())));
        }
        display.publish(frame); dirty = false;
        int signal = signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            LevelProxy.INSTANCE.updateNeighbourForOutputSignal(blockEntity.world.world().minecraftWorld(), LocationUtils.toBlockPos(blockEntity.pos), BlockStateUtils.getBlockOwner(blockEntity.blockState.customBlockState().minecraftState()));
        }
    }
    @Override public boolean hasElement() { return true; }
    @Override public void gatherElements(java.util.function.Consumer<BlockEntityElement> consumer) { consumer.accept(display); }
    @Override public void onLoad() { unloaded = false; this.plugin.track(this, true); syncStateFlags(blockEntity.blockState); display.activate(); dirty = recipeDirty = true; this.ticker.wakeUp(); render(); }
    @Override public void onUnload() { unloaded = true; this.plugin.track(this, false); display.deactivate(); }
    @Override public void preBlockStateChange(ImmutableBlockState state) { syncStateFlags(state); dirty = true; this.ticker.wakeUp(); }
    public void suppressDrops(boolean value) {
        this.suppressDrops = value;
        long revision = ++this.suppressRevision;
        if (value && this.blockEntity.world != null && this.plugin.isEnabled()) {
            Bukkit.getRegionScheduler().run(this.plugin, location(), task -> {
                if (!this.removed && this.suppressRevision == revision) {
                    this.suppressDrops = false;
                }
            });
        }
    }
    @Override public void onRemove() {
        if (removed) return; removed = true; this.plugin.track(this, false); display.deactivate();
        if (!suppressDrops && blockEntity.world != null && net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(world()))
            for (var stack : stacks) if (!stack.isEmpty()) world().dropItem(location().add(.5, .5, .5), stack);
        Arrays.setAll(stacks, ignored -> ItemStack.empty());
    }
    @Override public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(this.ticker);
    }
    @Override public void saveCustomData(CompoundTag tag) {
        var data = new CompoundTag(); data.putInt("version", 1); data.putInt("progress", progress); data.putInt("maximum", maximum);
        data.putBoolean("fermenting", this.fermenting); data.putBoolean("done", this.done);
        for (int slot = 0; slot < 4; slot++) if (!stacks[slot].isEmpty()) data.putString("slot_" + slot, net.kaleidoscope.lib.item.Items.encodeBytes(stacks[slot]));
        tag.put(ChineseFoodIds.PICKLE_JAR, data);
    }
    @Override public void loadCustomData(CompoundTag tag) {
        var data = tag.getCompound(ChineseFoodIds.PICKLE_JAR); if (data == null) return;
        if (data.getInt("version", 1) != 1) throw new IllegalArgumentException("Unsupported pickle jar inventory version");
        int loadedMaximum = data.getInt("maximum", 0), loadedProgress = data.getInt("progress", 0);
        if (loadedMaximum < 0 || loadedMaximum > 53_568_000 || loadedProgress < 0 || loadedProgress > loadedMaximum) throw new IllegalArgumentException("Invalid saved pickle jar progress");
        boolean loadedFermenting = data.getBoolean("fermenting", false);
        boolean loadedDone = data.getBoolean("done", false);
        if (!loadedFermenting && !loadedDone && loadedMaximum > 0) loadedFermenting = true;
        if (loadedFermenting && loadedDone) loadedDone = false;
        ItemStack[] prepared = new ItemStack[4];
        for (int slot = 0; slot < 4; slot++) {
            String value = data.getString("slot_" + slot, "");
            prepared[slot] = value.isEmpty() ? ItemStack.empty() : net.kaleidoscope.lib.item.Items.decodeBytes(value, 2_800_000);
            if (prepared[slot].getAmount() < 0 || prepared[slot].getAmount() > Math.min(4, prepared[slot].getMaxStackSize())) throw new IllegalArgumentException("Invalid pickle jar stack size");
        }
        System.arraycopy(prepared, 0, stacks, 0, 4); maximum = loadedMaximum; progress = loadedProgress;
        this.fermenting = loadedFermenting; this.done = loadedDone;
    }
    private final class JarInventory implements BukkitContainer, WorldlyContainer, InventoryHolder {
        private boolean usable(int slot) { return slot >= 0 && slot < 4 && owned() && !fermenting(); }
        @Override public int containerSize() { return 4; }
        @Override public boolean isEmpty() { return !owned() || signal() == 0; }
        @Override public Item getItem(int slot) { return usable(slot) ? ItemStackUtils.wrap(stacks[slot]) : Item.empty(); }
        @Override public Item removeItem(int slot, int count) {
            if (!usable(slot) || count <= 0 || stacks[slot].isEmpty()) return Item.empty();
            int removed = Math.min(count, stacks[slot].getAmount()); ItemStack result = stacks[slot].asQuantity(removed);
            stacks[slot].subtract(removed); inventoryChanged(); return ItemStackUtils.wrap(result);
        }
        @Override public Item removeItemNoUpdate(int slot) { return removeItem(slot, 4); }
        @Override public void setItem(int slot, Item item) {
            if (!usable(slot)) return;
            if (item == null || item.isEmpty()) {
                stacks[slot] = ItemStack.empty();
                inventoryChanged();
                return;
            }
            var stack = ((ItemStack) item.platformItem()).clone();
            if (stack.isEmpty()) {
                stacks[slot] = ItemStack.empty();
                inventoryChanged();
                return;
            }
            int limit = Math.min(4, Math.max(1, stack.getMaxStackSize()));
            if (stack.getAmount() > limit) {
                int overflow = stack.getAmount() - limit;
                ItemStack extra = stack.asQuantity(overflow);
                stack.setAmount(limit);
                stacks[slot] = stack;
                inventoryChanged();
                world().dropItem(location().add(0.5, 0.5, 0.5), extra);
                return;
            }
            stacks[slot] = stack; inventoryChanged();
        }
        @Override public int maxStackSize() { return 4; }
        @Override public void setChanged() { if (owned()) inventoryChanged(); }
        @Override public boolean stillValid(net.momirealms.craftengine.core.entity.player.Player player) { return owned() && blockEntity.isValid() && !fermenting(); }
        @Override public void clearContent() { if (owned() && !fermenting()) { Arrays.setAll(stacks, ignored -> ItemStack.empty()); inventoryChanged(); } }
        @Override public List<Item> contents() { return java.util.stream.IntStream.range(0, 4).mapToObj(this::getItem).toList(); }
        @Override public void setMaxStackSize(int size) { }
        @Override public WorldPosition position() { return blockEntity.world == null ? null : new WorldPosition(blockEntity.world.world(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z()); }
        @Override public int[] getSlotsForFace(Direction direction) { return owned() && !fermenting() ? SLOTS_ALL : SLOTS_EMPTY; }
        @Override public boolean canPlaceItem(int slot, Item item) {
            if (!usable(slot) || item == null || item.isEmpty()) return false;
            ItemStack candidate = (ItemStack) item.platformItem();
            int limit = Math.min(4, Math.max(1, candidate.getMaxStackSize()));
            return stacks[slot].isEmpty() || (stacks[slot].isSimilar(candidate) && stacks[slot].getAmount() < limit);
        }
        @Override public boolean canPlaceItemThroughFace(int slot, Item item, Direction direction) { return canPlaceItem(slot, item); }
        @Override public boolean canTakeItemThroughFace(int slot, Item item, Direction direction) { return usable(slot); }
        @Override public void onOpen(HumanEntity player) { }
        @Override public void onClose(HumanEntity player) { }
        @Override public List<HumanEntity> getViewers() { return List.of(); }
        @Override public InventoryHolder getOwner() { return this; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
