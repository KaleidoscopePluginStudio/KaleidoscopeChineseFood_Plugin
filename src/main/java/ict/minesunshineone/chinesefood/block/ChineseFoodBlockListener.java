package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.behavior.BowlStackBehavior;
import ict.minesunshineone.chinesefood.block.entity.BannerController;
import ict.minesunshineone.chinesefood.block.entity.CoupletController;
import ict.minesunshineone.chinesefood.block.entity.PickleJarController;
import ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import java.util.List;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructureAccess;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockAttemptPlaceEvent;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockBreakEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Consolidated block-break protection, drop-policy, and custom-block placement dispatcher.
 * Resolves {@link CraftEngineBlocks#getCustomBlockState(Block)} once per event instead of
 * scanning across 11 separate listeners on every vanilla block break.
 */
public final class ChineseFoodBlockListener implements Listener {
    private final StrawBedSleep bedSleep;

    public ChineseFoodBlockListener(StrawBedSleep bedSleep) {
        this.bedSleep = bedSleep;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        BannerTextDisplay.quit(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAttemptPlace(CustomBlockAttemptPlaceEvent event) {
        String id = event.customBlock().id().asString();
        if (!id.equals(ChineseFoodIds.PICKLE_JAR) && !id.equals(ChineseFoodIds.BOWL_STACK)) {
            return;
        }
        if (!Bukkit.isOwnedByCurrentRegion(event.player())
                || !Bukkit.isOwnedByCurrentRegion(event.location())
                || !BukkitCraftEngine.instance().antiGriefProvider().test(event.player(), Flag.PLACE, event.location())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCustomBreakProtect(CustomBlockBreakEvent event) {
        ImmutableBlockState state = event.blockState();
        if (BambooTableStructure.STRUCTURE.isMember(state)
                && !BambooTableStructure.STRUCTURE.canBreak(event.getPlayer(), event.location(), state)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCustomBreakMonitor(CustomBlockBreakEvent event) {
        BambooTableStructure.STRUCTURE.recordPlayerBreak(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreakProtect(BlockBreakEvent event) {
        Block block = event.getBlock();
        ImmutableBlockState state = CraftEngineBlocks.getCustomBlockState(block);
        if (state == null || state.isEmpty()) {
            return;
        }
        String id = state.owner().value().id().asString();
        if (id.equals(BannerGroups.ID)) {
            Location at = block.getLocation();
            BannerController member = BlockControllers.owned(at) ? BlockControllers.interactive(at, BannerController.class) : null;
            if (member == null) return;
            List<BannerController> group = BannerGroups.members(member);
            if (group.isEmpty()) {
                if (BannerGroups.missingMember(member) != null) event.setCancelled(true);
                return;
            }
            List<Location> targets = group.stream().map(BannerController::location).toList();
            if (!StructureAccess.canBreak(event.getPlayer(), targets, BannerGroups::known, (index, live) -> true)
                    || !group.equals(BannerGroups.members(member))) {
                event.setCancelled(true);
            }
            return;
        }
        if (id.equals(CoupletGroups.ID)) {
            Location at = block.getLocation();
            CoupletController member = BlockControllers.owned(at) ? BlockControllers.interactive(at, CoupletController.class) : null;
            if (member == null) return;
            List<CoupletController> group = CoupletGroups.members(member);
            if (group.isEmpty()) {
                if (CoupletGroups.missingMember(member) != null) event.setCancelled(true);
                return;
            }
            List<Location> targets = group.stream().map(CoupletController::location).toList();
            if (!StructureAccess.canBreak(event.getPlayer(), targets, BannerGroups::known, (index, live) -> true)
                    || !group.equals(CoupletGroups.members(member))) {
                event.setCancelled(true);
            }
            return;
        }
        if (id.equals(StrawBedStructure.ID)) {
            if (!this.bedSleep.canBreak(event.getPlayer(), block.getLocation(), state)) {
                event.setCancelled(true);
            }
            return;
        }
        if (BambooTableStructure.STRUCTURE.isMember(state)) {
            if (!BambooTableStructure.STRUCTURE.canBreak(event.getPlayer(), block.getLocation(), state)) {
                event.setCancelled(true);
            }
            return;
        }
        if (FreezerStructure.freezer(state)) {
            Location at = block.getLocation();
            Location other = FreezerStructure.other(at, state);
            if (!StructureAccess.canBreak(event.getPlayer(), List.of(at, other),
                    BlockControllers::owned, (index, live) -> index == 1)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakDrops(BlockBreakEvent event) {
        Block block = event.getBlock();
        ImmutableBlockState state = CraftEngineBlocks.getCustomBlockState(block);
        if (state == null || state.isEmpty()) {
            return;
        }
        String id = state.owner().value().id().asString();
        if (id.equals(BannerGroups.ID)) {
            Location at = block.getLocation();
            BannerController member = BlockControllers.owned(at) ? BlockControllers.interactive(at, BannerController.class) : null;
            if (member != null) {
                member.drops(event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE);
            }
            return;
        }
        if (id.equals(CoupletGroups.ID)) {
            Location at = block.getLocation();
            CoupletController member = BlockControllers.owned(at) ? BlockControllers.interactive(at, CoupletController.class) : null;
            if (member != null) {
                member.drops(event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE);
            }
            return;
        }
        if (id.equals(StrawBedStructure.ID)) {
            this.bedSleep.recordBreakPolicy(event, state);
            return;
        }
        if (id.equals(ChineseFoodIds.PICKLE_JAR)) {
            PickleJarController controller = BlockControllers.existing(block.getWorld(),
                    new BlockPos(block.getX(), block.getY(), block.getZ()), PickleJarController.class);
            if (controller != null) {
                controller.suppressDrops(!event.isDropItems());
            }
            return;
        }
        if (id.equals(ChineseFoodIds.BOWL_STACK)) {
            var controller = BowlStackBehavior.controller(block.getLocation());
            if (controller != null) {
                controller.drops(event.isDropItems());
            }
            return;
        }
        if (FreezerStructure.freezer(state)) {
            Location at = block.getLocation();
            boolean correctTool = event.isDropItems()
                    && event.getPlayer().getGameMode() != GameMode.CREATIVE
                    && BlockStateUtils.isCorrectTool(state, ItemStackUtils.wrap(event.getPlayer().getInventory().getItemInMainHand()));
            for (Location location : new Location[] {at, FreezerStructure.other(at, state)}) {
                if (!BlockControllers.owned(location)) continue;
                var controller = FreezerStructure.controller(location);
                if (controller != null) {
                    controller.dropPolicy(event.isDropItems(), correctTool);
                }
            }
        }
    }
}
