package ict.minesunshineone.chinesefood.ui;

import net.momirealms.craftengine.libraries.adventure.text.Component;
import net.momirealms.craftengine.libraries.adventure.key.Key;
import net.momirealms.craftengine.libraries.adventure.text.format.NamedTextColor;

/** Zero-width title overlays leave the native container and every item component untouched. */
public final class FreezerTitle {
    private FreezerTitle() { }
    public static int pixels(int progress, int total) {
        return total <= 0 || progress >= total ? -1 : (int) ((long) progress * 12 / total);
    }
    public static String overlay(boolean top, int[] levels) {
        if (levels.length != (top ? 36 : 54)) throw new IllegalArgumentException("Wrong freezer zone size");
        var result = new StringBuilder();
        for (int slot = 0; slot < levels.length; slot++) {
            int level = levels[slot];
            if (level == -1) continue;
            if (level < 0 || level > 11) throw new IllegalArgumentException("Invalid freezer progress width");
            int x = 2 + slot % 9 * 18;
            result.append((char) (0xe000 + 180 + x));
            result.append((char) (0xe300 + (top ? 0 : 72) + slot / 9 * 12 + level));
            result.append((char) (0xe000 + 180 - x - 13));
        }
        return result.toString();
    }
    public static Component component(boolean top, String overlay) {
        return Component.text(overlay, NamedTextColor.WHITE).font(Key.key("kaleidoscope_chinesefood:freezer_progress"))
                .append(Component.text(top ? "冰箱 · 冷藏室" : "冰箱 · 冷冻室", NamedTextColor.DARK_GRAY).font(Key.key("minecraft:default")));
    }
}
