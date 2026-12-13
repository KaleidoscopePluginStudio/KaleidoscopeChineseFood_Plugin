package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.chinesefood.block.entity.BowlStackController;
import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import ict.minesunshineone.chinesefood.block.entity.PickleJarController;
import java.util.List;
import net.kaleidoscope.lib.hud.BlockHudAccess;
import net.kaleidoscope.lib.hud.BlockHudSnapshot;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Look-at BlockHUD provider for Kaleidoscope ChineseFood interactive blocks. */
public final class ChineseFoodBlockHud {
    private static final int ACCENT_PICKLE = 0xFFD68C45;
    private static final int ACCENT_FREEZER = 0xFF7AD7F0;
    private static final int ACCENT_BOWL = 0xFFD4A75A;
    private static final int COLOR_MUTED = 0xFFA6ADB8;
    private static final int COLOR_READY = 0xFF7CE87C;

    private ChineseFoodBlockHud() {
    }

    public static BlockHudSnapshot provide(Player player, Block block, BlockFace face, Location hitLocation) {
        BlockHudAccess access = BlockHudAccess.target(player, block);
        var entity = access == null ? null : access.entity();
        if (entity == null) return null;
        PickleJarController pickleJar = entity.controller.get(PickleJarController.class, 0);
        if (pickleJar != null) {
            return providePickleJar(player, pickleJar);
        }
        FreezerController freezer = entity.controller.get(FreezerController.class, 0);
        if (freezer != null) {
            return provideFreezer(player, freezer);
        }
        BowlStackController bowlStack = entity.controller.get(BowlStackController.class, 0);
        if (bowlStack != null) {
            return provideBowlStack(player, bowlStack);
        }
        return null;
    }

    private static BlockHudSnapshot providePickleJar(Player player, PickleJarController jar) {
        List<ItemStack> items = jar.snapshotItems();
        int totalCount = 0;
        for (ItemStack stack : items) {
            totalCount += stack.getAmount();
        }
        String subtitle;
        if (jar.fermenting()) {
            subtitle = "发酵中";
        } else if (jar.done()) {
            subtitle = "发酵完成";
        } else if (jar.open()) {
            subtitle = "已开盖";
        } else {
            subtitle = "已关盖";
        }
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block.kaleidoscope_chinesefood.pickle_jar", "腌菜罐"))
                .accentColor(ACCENT_PICKLE)
                .subtitle(subtitle)
                .bottomCounter(totalCount + " / 16");
        if (items.isEmpty()) {
            builder.line("空", COLOR_MUTED);
        } else {
            for (ItemStack stack : items) {
                builder.item(player, stack);
            }
        }
        if (jar.fermenting() && jar.maximum() > 0) {
            int max = jar.maximum();
            int prog = Math.min(max, Math.max(0, jar.progress()));
            int remainingSec = Math.max(0, (max - prog + 19) / 20);
            builder.bar("发酵进度", (float) prog / (float) max, ACCENT_PICKLE, formatSeconds(remainingSec));
        } else if (jar.done() && !items.isEmpty()) {
            builder.line("发酵已完成，开盖取出", COLOR_READY);
        }
        return builder.build();
    }

    private static BlockHudSnapshot provideFreezer(Player player, FreezerController freezer) {
        FreezerController.HudSummary summary = freezer.hudSummary();
        if (summary == null) {
            return null;
        }
        String subtitle = summary.top()
                ? BlockHudSnapshot.tr("container.kaleidoscope_chinesefood.freezer_top", "冷藏层")
                : BlockHudSnapshot.tr("container.kaleidoscope_chinesefood.freezer_bottom", "冷冻层");
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block.kaleidoscope_chinesefood.freezer", "冰箱"))
                .accentColor(ACCENT_FREEZER)
                .subtitle(subtitle)
                .bottomCounter(summary.usedSlots() + " / " + summary.totalSlots());
        List<FreezerController.HudItem> items = summary.items();
        if (items.isEmpty()) {
            builder.line("空", COLOR_MUTED);
        } else {
            boolean compact = items.size() > 4;
            for (FreezerController.HudItem entry : items) {
                if (compact) {
                    builder.gridItem(player, entry.stack(), entry.totalCount());
                } else {
                    builder.item(player, entry.stack(), entry.totalCount());
                }
            }
        }
        if (summary.activeSlots() > 0) {
            String label = (summary.top() ? "冷藏进度" : "冷冻进度") + " (" + summary.activeSlots() + ")";
            int remSec = Math.max(0, (summary.minRemainingTicks() + 19) / 20);
            builder.bar(label, summary.bestProgress(), ACCENT_FREEZER, formatSeconds(remSec));
        }
        return builder.build();
    }

    private static BlockHudSnapshot provideBowlStack(Player player, BowlStackController bowlStack) {
        ItemStack stack = bowlStack.snapshotBowl();
        int count = stack.isEmpty() ? 0 : stack.getAmount();
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block.kaleidoscope_chinesefood.bowl_stack", "盘架"))
                .accentColor(ACCENT_BOWL)
                .bottomCounter(count + " / 3");
        if (stack.isEmpty()) {
            builder.line("空", COLOR_MUTED);
        } else {
            builder.item(player, stack, count);
        }
        return builder.build();
    }

    private static String formatSeconds(int seconds) {
        if (seconds >= 60) {
            int mins = seconds / 60;
            int secs = seconds % 60;
            return mins + "m " + (secs < 10 ? "0" : "") + secs + "s";
        }
        return seconds + "s";
    }
}
