package ict.minesunshineone.chinesefood.event;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.FireworkExplodeEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** Vanilla rockets retain their real color/trail/flicker; only marked bursts add the greeting. */
public final class NewYearFireworks implements Listener {
    private static final NamespacedKey MARK = new NamespacedKey("kaleidoscope_chinesefood", "new_year");
    private static final String[][] GLYPHS = {
        {"....#........#..", "....##...######.", "..######.##.....", "..##..#..##.....", "...#..#..##.....", ".##############.", "....##...##.#...", "....##...#..#...", "..########..#...", "....##...#..#...", "..#####..#..#...", "..#.##.###..#...", ".##.##.##...#...", ".#.###.#....#...", "....#.......#..."},
        {"....##..........", "....#...........", "...############.", "...#....#.......", "..#.....#.......", ".#......#.......", "...###########..", "...##...#.......", "...##...#.......", ".##############.", "........#.......", "........#.......", "........#.......", "........#.......", "........#......."},
        {"...#....##......", "...#....##......", "...#....##......", "...#..########..", "...###..##..##..", ".###.#..##..##..", ".#.#....##..##..", "...#.##########.", "...#....###.....", "...#....#.#.....", "...#...##.##....", "...#...##..#....", "...#..##...##...", "...#.##.....###.", "...###.......##."},
        {"..........###...", "...##########...", "...##...........", "...#....##......", "...#....#.......", "...#....#.......", "..#############.", "...#....#.......", ".....#..#.......", "....###.#..#....", "....#...#...#...", "...#....#...##..", "..#.....#....#..", ".#....###....#..", ".......##......."}
    };
    public static void mark(ItemMeta meta) {
        meta.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte)1);
        meta.lore(List.of(Component.translatable("item.minecraft.firework_star.shape.kaleidoscope_chinesefood:new_year")));
    }
    private static boolean marked(ItemMeta meta) { return meta != null && meta.getPersistentDataContainer().has(MARK, PersistentDataType.BYTE); }
    public static ItemStack gift() {
        var rocket = new ItemStack(Material.FIREWORK_ROCKET, 8);
        var meta = (FireworkMeta) rocket.getItemMeta();
        meta.setPower(1);
        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BURST).withColor(DyeColor.RED.getFireworkColor()).build());
        mark(meta);
        rocket.setItemMeta(meta);
        return rocket;
    }
    @EventHandler(priority = EventPriority.HIGH)
    public void craft(PrepareItemCraftEvent event) {
        var result = event.getInventory().getResult();
        if (result == null || result.getType() != Material.FIREWORK_ROCKET && result.getType() != Material.FIREWORK_STAR) return;
        for (var input : event.getInventory().getMatrix()) {
            if (input == null || input.getType() != Material.FIREWORK_STAR || !marked(input.getItemMeta())) continue;
            var output = result.clone();
            output.editMeta(NewYearFireworks::mark);
            event.getInventory().setResult(output);
            return;
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explode(FireworkExplodeEvent event) {
        var rocket = event.getEntity();
        var meta = rocket.getFireworkMeta();
        if (!marked(meta) || meta.getEffects().isEmpty()) return;
        var colors = meta.getEffects().getFirst().getColors();
        if (colors.isEmpty()) return;
        var center = rocket.getLocation();
        for (var viewer : rocket.getTrackedBy()) {
            if (!Bukkit.isOwnedByCurrentRegion(viewer) || viewer.getLocation().distanceSquared(center) > 4096) continue;
            double angle = Math.toRadians(viewer.getYaw());
            double xStep = -Math.cos(angle)*.22, zStep = -Math.sin(angle)*.22;
            int index = 0;
            for (int g = 0; g < GLYPHS.length; g++) for (int row = 0; row < GLYPHS[g].length; row++) {
                String bits = GLYPHS[g][row];
                for (int col = 0; col < bits.length(); col++) if (bits.charAt(col) == '#') {
                    double x = g*17 + col - 33;
                    viewer.spawnParticle(Particle.DUST, center.getX()+x*xStep, center.getY()+(7-row)*.22,
                            center.getZ()+x*zStep, 1, 0, 0, 0, 0, new Particle.DustOptions(colors.get(index++ % colors.size()), 1.35f));
                }
            }
        }
    }
}
