package ict.minesunshineone.chinesefood.block.entity;

import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import ict.minesunshineone.chinesefood.recipe.FreezerRecipes;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import ict.minesunshineone.chinesefood.recipe.FreezerProgress;
import ict.minesunshineone.chinesefood.block.FreezerStructure;
import ict.minesunshineone.chinesefood.ui.FreezerTitle;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.world.BukkitContainer;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.entity.tick.SleepingBlockEntityTicker;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.*;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.inventory.CraftInventoryProxy;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** One actual container per half, with native vanilla inventory transactions and independent slot progress. */
public final class FreezerController extends BlockEntityController implements InventoryHolder {
    private static final AtomicInteger OPEN_FREEZERS = new AtomicInteger();

    public static int openFreezerCount() {
        return OPEN_FREEZERS.get();
    }
    private final KaleidoscopeChineseFoodPlugin plugin;
    private final SleepingBlockEntityTicker<FreezerController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, block, controller) -> controller.tick());
    private final boolean top;
    private final Item[] stacks;
    private final FreezerProgress progress;
    private final Inventory inventory;
    private final Object container;
    private record Viewer(HumanEntity player, boolean active, String overlay) { }
    private static final int PROGRESS_SYNC_INTERVAL = 5;
    private static final int PROGRESS_DIRTY_INTERVAL = 20;
    private static final int[] SLOTS_36 = java.util.stream.IntStream.range(0, 36).toArray();
    private static final int[] SLOTS_54 = java.util.stream.IntStream.range(0, 54).toArray();
    private static final int[] SLOTS_EMPTY = new int[0];
    private final Map<UUID, Viewer> viewers = new ConcurrentHashMap<>();
    private final Set<String> missingOutputs = new HashSet<>();
    private final int[] currentLevels;
    private final int[] cachedLevels;
    private String cachedOverlay = "";
    private int viewSyncTick;
    private int dirtyTick;
    private long activeSlotsMask;
    private long recipeRevision = -1L;
    // Allocated only for an appliance with processable items. Native inventory writes and
    // setChanged refresh the affected matches; recipe/policy revisions invalidate the whole view.
    private FreezerRecipes.Recipe[] matches;
    private Object policyRevision;
    private long inventoryRevision;
    private boolean removed, unloaded, suppressDrops, bodyDrops = true;
    private long dropPolicyRevision;
    private long cachedHudRevision = -1L;
    private long progressRevision, cachedProgressRevision = -1L;
    private HudSummary cachedHudSummary;
    public FreezerController(BlockEntity entity, KaleidoscopeChineseFoodPlugin plugin) {
        super(entity); this.plugin = plugin; top = FreezerStructure.top(entity.blockState);
        progress = new FreezerProgress(top); stacks = new Item[progress.size()]; Arrays.setAll(stacks, ignored -> Item.empty());
        currentLevels = new int[stacks.length]; cachedLevels = new int[stacks.length];
        Arrays.fill(currentLevels, -1); Arrays.fill(cachedLevels, -1);
        container = CraftEngine.instance().platform().createContainer(new FreezerInventory());
        inventory = CraftInventoryProxy.INSTANCE.newInstance(container);
    }
    private org.bukkit.World world() { return (org.bukkit.World) blockEntity.world.world().platformWorld(); }
    public Location location() {
        return new Location(world(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z());
    }
    public boolean owned() { return plugin.isEnabled() && !removed && !unloaded && blockEntity.world != null && Bukkit.isOwnedByCurrentRegion(world(), blockEntity.pos.x() >> 4, blockEntity.pos.z() >> 4); }
    public boolean accessible(Player player) {
        if (!owned() || !Bukkit.isOwnedByCurrentRegion(player) || !blockEntity.isValid() || player.getWorld() != world()) return false;
        return reachable(player.getLocation());
    }
    public boolean reachable(Location target) {
        if (blockEntity.world == null || target.getWorld() != world()) return false;
        double dx = target.getX() - (blockEntity.pos.x() + 0.5);
        double dy = target.getY() - (blockEntity.pos.y() + 0.5);
        double dz = target.getZ() - (blockEntity.pos.z() + 0.5);
        return dx * dx + dy * dy + dz * dz <= 64.0;
    }
    @Override public Inventory getInventory() { return inventory; }
    public Object container() { return owned() ? container : null; }
    public boolean top() { return top; }

    public record HudItem(ItemStack stack, int totalCount) {
        @Override public ItemStack stack() { return stack.clone(); }
    }
    public record HudSummary(boolean top, int totalSlots, int usedSlots, int activeSlots,
                             float bestProgress, int minRemainingTicks, List<HudItem> items) { }

    public HudSummary hudSummary() {
        if (!owned()) {
            return null;
        }
        HudSummary previous = cachedHudSummary;
        boolean sameInventory = previous != null && cachedHudRevision == inventoryRevision;
        if (sameInventory && cachedProgressRevision == progressRevision) return previous;
        int usedSlots = 0;
        List<HudItem> items;
        if (sameInventory) {
            usedSlots = previous.usedSlots();
            items = previous.items();
        } else {
            List<HudItem> samples = new ArrayList<>(8);
            for (Item item : stacks) {
                if (item.isEmpty()) continue;
                usedSlots++;
                ItemStack stack = (ItemStack) item.platformItem();
                if (stack == null || stack.isEmpty()) continue;
                int i = 0;
                while (i < samples.size() && !samples.get(i).stack.isSimilar(stack)) i++;
                if (i < samples.size()) {
                    HudItem prior = samples.get(i);
                    samples.set(i, new HudItem(prior.stack, prior.totalCount + stack.getAmount()));
                } else if (i < 8) samples.add(new HudItem(stack.asOne(), stack.getAmount()));
            }
            items = List.copyOf(samples);
        }
        int active = 0, remaining = Integer.MAX_VALUE;
        float best = 0;
        for (long mask = activeSlotsMask; mask != 0; mask &= mask - 1) {
            int slot = Long.numberOfTrailingZeros(mask);
            int total = progress.total(slot);
            if (total <= 0 || stacks[slot].isEmpty()) continue;
            int done = Math.min(total, Math.max(0, progress.progress(slot)));
            active++;
            remaining = Math.min(remaining, total - done);
            best = Math.max(best, (float) done / total);
        }
        cachedHudRevision = inventoryRevision;
        cachedProgressRevision = progressRevision;
        return cachedHudSummary = new HudSummary(top, stacks.length, usedSlots, active, best,
                active == 0 ? 0 : remaining, items);
    }
    public boolean open(Player player) {
        if (!accessible(player)) return false;
        var view = player.openInventory(inventory);
        if (view != null) { view.setTitle(top ? "冰箱 · 冷藏室" : "冰箱 · 冷冻室"); refreshViews(); }
        return view != null;
    }
    private void dirty() {
        this.inventoryRevision++;
        if (blockEntity.world != null) blockEntity.world.blockEntityChanged(blockEntity.pos);
    }
    private boolean resolveSlot(int slot) {
        Item stack = stacks[slot];
        var recipe = stack.isEmpty() ? null : plugin.freezers().match(top, stack.id());
        if (recipe != null && matches == null) matches = new FreezerRecipes.Recipe[stacks.length];
        if (matches != null) matches[slot] = recipe;
        return recipe != null || progress.progress(slot) != 0 || progress.total(slot) != 0;
    }
    private void recomputeSlot(int slot) {
        if (resolveSlot(slot)) {
            activeSlotsMask |= 1L << slot;
            ticker.wakeUp();
        } else activeSlotsMask &= ~(1L << slot);
    }
    private void recomputeAllSlots() {
        long revision = plugin.freezers().revision();
        Object policy = CraftingPolicy.revision();
        long mask = 0;
        for (int slot = 0; slot < stacks.length; slot++) {
            if (resolveSlot(slot)) mask |= 1L << slot;
        }
        activeSlotsMask = mask;
        recipeRevision = revision;
        policyRevision = policy;
        cachedHudSummary = null;
        if (mask != 0L) ticker.wakeUp();
        else matches = null;
    }
    public void wakeUp() { recipeRevision = -1; ticker.wakeUp(); }
    private void door(boolean value) {
        if (!owned()) return;
        var state = blockEntity.blockState;
        boolean current = top ? FreezerStructure.upperOpen(state) : FreezerStructure.lowerOpen(state);
        if (current == value) return;
        var next = top
                ? FreezerStructure.withDoorState(state, true, value, FreezerStructure.lowerOpen(state))
                : FreezerStructure.withDoorState(state, false, false, value);
        if (!CraftEngineBlocks.place(location(), next, false)) throw new IllegalStateException("Cannot update freezer door");
        blockEntity.setBlockState(next); dirty();
        world().playSound(location(), value ? "kaleidoscope_chinesefood:freezer_open" : "kaleidoscope_chinesefood:freezer_close", .3f, 1);
    }
    private void viewerOpen(HumanEntity player) {
        if (!owned()) return;
        if (viewers.put(player.getUniqueId(), new Viewer(player, player.getGameMode() != GameMode.SPECTATOR, null)) == null) {
            OPEN_FREEZERS.incrementAndGet();
        }
        if (player.getGameMode() != GameMode.SPECTATOR) door(true);
    }
    private void viewerClose(HumanEntity player) {
        if (viewers.remove(player.getUniqueId()) != null) {
            OPEN_FREEZERS.decrementAndGet();
        }
        Runnable close = () -> { if (owned() && viewers.values().stream().noneMatch(Viewer::active)) door(false); };
        if (owned()) close.run();
        else if (blockEntity.world != null && plugin.isEnabled()) Bukkit.getRegionScheduler().execute(plugin, world(), blockEntity.pos.x() >> 4, blockEntity.pos.z() >> 4, close);
    }
    public void closeViews() {
        for (var entry : List.copyOf(viewers.entrySet())) {
            if (viewers.remove(entry.getKey()) != null) {
                OPEN_FREEZERS.decrementAndGet();
            }
            if (!(entry.getValue().player instanceof Player player)) continue;
            Runnable close = () -> {
                if (player.getOpenInventory().getTopInventory().getHolder(false) == this) player.closeInventory();
            };
            if (Bukkit.isOwnedByCurrentRegion(player)) close.run();
            else {
                var scheduler = plugin.isEnabled() ? plugin : Bukkit.getPluginManager().getPlugin("CraftEngine");
                if (scheduler != null && scheduler.isEnabled()) player.getScheduler().run(scheduler, task -> close.run(), null);
            }
        }
    }
    public void tick() {
        long currentRevision = this.plugin.freezers().revision();
        boolean stale = recipeRevision != currentRevision || policyRevision != CraftingPolicy.revision();
        if (activeSlotsMask == 0L && !stale) {
            this.ticker.sleep();
            return;
        }
        if (!owned()) return;
        if (stale) {
            recomputeAllSlots();
            if (this.activeSlotsMask == 0L) {
                this.ticker.sleep();
                return;
            }
        }
        boolean changed = false;
        boolean completed = false;
        long mask = this.activeSlotsMask;
        while (mask != 0L) {
            int slot = Long.numberOfTrailingZeros(mask);
            mask &= mask - 1L;
            Item stack = this.stacks[slot];
            var recipe = stack.isEmpty() || matches == null ? null : matches[slot];
            if (recipe == null) {
                if (this.progress.progress(slot) != 0 || this.progress.total(slot) != 0) {
                    this.progress.clear(slot);
                    changed = true;
                    completed = true;
                }
                this.activeSlotsMask &= ~(1L << slot);
                continue;
            }
            if (this.progress.advance(slot, recipe.baseTime(), stack.count())) {
                // Native container mirrors can be changed in place. Never pay out a stale match.
                if (plugin.freezers().match(top, stack.id()) != recipe) {
                    recomputeSlot(slot);
                    continue;
                }
                int expectedCount = stack.count();
                ItemStack result = Items.create(recipe.result(), expectedCount);
                boolean fits = result != null && result.getAmount() == stack.count() && result.getAmount() <= result.getMaxStackSize();
                if (!fits) {
                    if (this.missingOutputs.add(recipe.result())) {
                        this.plugin.getLogger().warning("Freezer output unavailable/too small for complete input stack: " + recipe.result() + "; preserving input");
                    }
                    // Keep the entire original stack and retry only after an inventory or recipe change.
                    this.activeSlotsMask &= ~(1L << slot);
                    this.progress.clear(slot);
                    completed = true;
                    continue;
                }
                if (recipe.quality() != null && !recipe.quality().transfer((ItemStack) stack.platformItem(), result)) {
                    // Keep the entire original stack and retry only after an inventory or recipe change.
                    this.activeSlotsMask &= ~(1L << slot);
                    this.progress.clear(slot);
                    completed = true;
                    continue;
                }
                if (stack != stacks[slot] || stack.count() != expectedCount
                        || plugin.freezers().match(top, stack.id()) != recipe) {
                    recomputeSlot(slot);
                    continue;
                }
                this.stacks[slot] = ItemStackUtils.wrap(result);
                this.progress.clear(slot);
                recomputeSlot(slot);
                completed = true;
            }
            changed = true;
        }
        if (changed || completed) progressRevision++;
        if (completed) {
            this.dirtyTick = 0;
            dirty();
        } else if (changed && ++this.dirtyTick >= PROGRESS_DIRTY_INTERVAL) {
            this.dirtyTick = 0;
            blockEntity.world.blockEntityChanged(blockEntity.pos);
        }
        if (!this.viewers.isEmpty()) {
            this.viewSyncTick++;
            if (completed || (changed && this.viewSyncTick >= PROGRESS_SYNC_INTERVAL)) {
                refreshViews();
            }
        }
        if (this.activeSlotsMask == 0L) {
            matches = null;
            this.ticker.sleep();
        }
    }
    private void refreshViews() {
        // Throttle scans, not just packets: one progress pixel can take hundreds of ticks.
        viewSyncTick = 0;
        if (viewers.isEmpty()) return;
        boolean levelsChanged = false;
        for (int slot = 0; slot < currentLevels.length; slot++) {
            int next = stacks[slot].isEmpty() ? -1 : FreezerTitle.pixels(progress.progress(slot), progress.total(slot));
            currentLevels[slot] = next;
            if (next != cachedLevels[slot]) {
                levelsChanged = true;
            }
        }
        if (levelsChanged) {
            System.arraycopy(currentLevels, 0, cachedLevels, 0, currentLevels.length);
            cachedOverlay = FreezerTitle.overlay(top, cachedLevels);
        }
        String overlay = cachedOverlay;
        for (var entry : viewers.entrySet()) {
            Viewer viewer = entry.getValue();
            if (overlay.equals(viewer.overlay) || !(viewer.player instanceof Player player) || !Bukkit.isOwnedByCurrentRegion(player)) continue;
            if (player.getOpenInventory().getTopInventory().getHolder(false) != this) continue;
            var adapted = BukkitAdaptor.adapt(player); if (adapted == null) continue;
            CraftEngine.instance().guiManager().updateInventoryTitle(adapted, FreezerTitle.component(top, overlay));
            // Open-screen updates reset client slots; immediately resend the same native contents and cursor.
            player.updateInventory();
            viewers.replace(entry.getKey(), viewer, new Viewer(player, viewer.active, overlay));
        }
    }
    @Override public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(this.ticker);
    }
    @Override public void onLoad() { unloaded = false; plugin.track(this, true); recomputeAllSlots(); this.ticker.wakeUp(); door(false); }
    @Override public void onUnload() { unloaded = true; plugin.track(this, false); closeViews(); }
    public void suppressDrops(boolean value) { suppressDrops = value; }
    public void dropPolicy(boolean contents, boolean body) {
        suppressDrops = !contents; bodyDrops = body; long revision = ++dropPolicyRevision;
        Bukkit.getRegionScheduler().run(plugin, location(), task -> {
            if (!removed && dropPolicyRevision == revision) { suppressDrops = false; bodyDrops = true; }
        });
    }
    @Override public void onRemove() {
        if (removed) return; removed = true; plugin.track(this, false); closeViews();
        if (!suppressDrops && blockEntity.world != null && net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(world())) {
            Location dropAt = location().add(.5, .5, .5);
            for (var stack : stacks) if (!stack.isEmpty()) world().dropItem(dropAt, (ItemStack) stack.platformItem());
        }
        Arrays.setAll(stacks, ignored -> Item.empty());
        if (blockEntity.world != null) FreezerStructure.removeOther(location(), blockEntity.blockState, !suppressDrops, bodyDrops);
    }
    @Override public void saveCustomData(CompoundTag tag) {
        var data = new CompoundTag(); data.putInt("version", 1); data.putInt("size", stacks.length);
        for (int slot = 0; slot < stacks.length; slot++) {
            if (!stacks[slot].isEmpty()) data.putString("slot_" + slot, net.kaleidoscope.lib.item.Items.encodeBytes((ItemStack) stacks[slot].platformItem()));
            data.putInt("progress_" + slot, progress.progress(slot)); data.putInt("total_" + slot, progress.total(slot));
        }
        tag.put(ChineseFoodIds.FREEZER, data);
    }
    @Override public void loadCustomData(CompoundTag tag) {
        var data = tag.getCompound(ChineseFoodIds.FREEZER); if (data == null) return;
        if (data.getInt("version", 1) != 1 || data.getInt("size", stacks.length) != stacks.length) throw new IllegalArgumentException("Freezer zone inventory size/version mismatch");
        Item[] prepared = new Item[stacks.length]; var loaded = new FreezerProgress(top);
        for (int slot = 0; slot < prepared.length; slot++) {
            String encoded = data.getString("slot_" + slot, "");
            prepared[slot] = encoded.isEmpty() ? Item.empty() : ItemStackUtils.wrap(net.kaleidoscope.lib.item.Items.decodeBytes(encoded, 2_800_000));
            if (prepared[slot].count() < 0 || prepared[slot].count() > Math.min(64, prepared[slot].maxStackSize())) throw new IllegalArgumentException("Invalid freezer stack size");
            loaded.restore(slot, data.getInt("progress_" + slot, 0), data.getInt("total_" + slot, 0));
        }
        System.arraycopy(prepared, 0, stacks, 0, stacks.length);
        for (int slot = 0; slot < stacks.length; slot++) progress.restore(slot, loaded.progress(slot), loaded.total(slot));
        recomputeAllSlots();
    }
    private final class FreezerInventory implements BukkitContainer, WorldlyContainer {
        private boolean valid(int slot) { return owned() && slot >= 0 && slot < stacks.length; }
        @Override public int containerSize() { return stacks.length; }
        @Override public boolean isEmpty() {
            if (!owned()) return true;
            for (Item item : stacks) if (!item.isEmpty()) return false;
            return true;
        }
        @Override public Item getItem(int slot) { return valid(slot) ? stacks[slot] : Item.empty(); }
        @Override public Item removeItem(int slot, int count) {
            if (!valid(slot) || count < 1 || stacks[slot].isEmpty()) return Item.empty();
            int taken = Math.min(count, stacks[slot].count()); var item = stacks[slot].copyWithCount(taken); stacks[slot].shrink(taken); recomputeSlot(slot); dirty();
            return item;
        }
        @Override public Item removeItemNoUpdate(int slot) { return removeItem(slot, 64); }
        @Override public void setItem(int slot, Item item) {
            if (!valid(slot)) return;
            if (item == null || item.isEmpty()) {
                stacks[slot] = Item.empty();
                recomputeSlot(slot);
                dirty();
                return;
            }
            int limit = Math.min(64, Math.max(1, item.maxStackSize()));
            if (item.count() > limit) {
                int overflow = item.count() - limit;
                ItemStack extra = ((ItemStack) item.platformItem()).asQuantity(overflow);
                stacks[slot] = item.copyWithCount(limit);
                recomputeSlot(slot);
                dirty();
                world().dropItem(location().add(0.5, 0.5, 0.5), extra);
                return;
            }
            stacks[slot] = item; recomputeSlot(slot); dirty();
        }
        @Override public int maxStackSize() { return 64; }
        @Override public void setChanged() { if (owned()) { recomputeAllSlots(); dirty(); } }
        @Override public boolean stillValid(net.momirealms.craftengine.core.entity.player.Player player) { return player.platformPlayer() instanceof Player actor && accessible(actor); }
        @Override public void clearContent() { if (owned()) { Arrays.setAll(stacks, ignored -> Item.empty()); recomputeAllSlots(); dirty(); } }
        @Override public List<Item> contents() { return java.util.stream.IntStream.range(0, stacks.length).mapToObj(this::getItem).toList(); }
        @Override public void setMaxStackSize(int size) { }
        @Override public WorldPosition position() { return blockEntity.world == null ? null : new WorldPosition(blockEntity.world.world(), blockEntity.pos.x(), blockEntity.pos.y(), blockEntity.pos.z()); }
        @Override public int[] getSlotsForFace(Direction direction) { return owned() ? (top ? SLOTS_36 : SLOTS_54) : SLOTS_EMPTY; }
        @Override public boolean canPlaceItemThroughFace(int slot, Item item, Direction direction) { return valid(slot); }
        @Override public boolean canTakeItemThroughFace(int slot, Item item, Direction direction) { return valid(slot); }
        @Override public void onOpen(HumanEntity player) { viewerOpen(player); }
        @Override public void onClose(HumanEntity player) { viewerClose(player); }
        @Override public List<HumanEntity> getViewers() { return viewers.values().stream().map(Viewer::player).toList(); }
        @Override public InventoryHolder getOwner() { return FreezerController.this; }
    }
}
