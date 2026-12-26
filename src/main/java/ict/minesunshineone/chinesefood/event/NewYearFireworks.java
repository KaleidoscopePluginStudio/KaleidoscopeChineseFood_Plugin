package ict.minesunshineone.chinesefood.event;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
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
    private static final Component LORE_LINE = Component.translatable("item.minecraft.firework_star.shape.kaleidoscope_chinesefood:new_year");
    private static final int MAX_BURSTS_PER_TICK = 12;
    private static final int MAX_BURSTS_PER_CHUNK_PER_TICK = 4;
    private static final int MAX_VIEWERS_PER_BURST = 24;
    private static final long TICK_WINDOW_NANOS = 50_000_000L;
    private static final String[][] GLYPHS = {
        {"....#........#..", "....##...######.", "..######.##.....", "..##..#..##.....", "...#..#..##.....", ".##############.", "....##...##.#...", "....##...#..#...", "..########..#...", "....##...#..#...", "..#####..#..#...", "..#.##.###..#...", ".##.##.##...#...", ".#.###.#....#...", "....#.......#..."},
        {"....##..........", "....#...........", "...############.", "...#....#.......", "..#.....#.......", ".#......#.......", "...###########..", "...##...#.......", "...##...#.......", ".##############.", "........#.......", "........#.......", "........#.......", "........#.......", "........#......."},
        {"...#....##......", "...#....##......", "...#....##......", "...#..########..", "...###..##..##..", ".###.#..##..##..", ".#.#....##..##..", "...#.##########.", "...#....###.....", "...#....#.#.....", "...#...##.##....", "...#...##..#....", "...#..##...##...", "...#.##.....###.", "...###.......##."},
        {"..........###...", "...##########...", "...##...........", "...#....##......", "...#....#.......", "...#....#.......", "..#############.", "...#....#.......", ".....#..#.......", "....###.#..#....", "....#...#...#...", "...#....#...##..", "..#.....#....#..", ".#....###....#..", ".......##......."}
    };
    private final AtomicLong burstWindow = new AtomicLong(-1L);
    private final AtomicInteger globalBursts = new AtomicInteger();
    private final ConcurrentHashMap<Long, AtomicInteger> chunkBursts = new ConcurrentHashMap<>();

    public static void mark(ItemMeta meta) {
        meta.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
        List<Component> existing = meta.lore();
        if (existing == null || existing.isEmpty()) {
            meta.lore(List.of(LORE_LINE));
            return;
        }
        if (existing.contains(LORE_LINE)) {
            return;
        }
        List<Component> updated = new ArrayList<>(existing.size() + 1);
        updated.addAll(existing);
        updated.add(LORE_LINE);
        meta.lore(updated);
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

    private boolean allowBurst(Location center) {
        long window = System.nanoTime() / TICK_WINDOW_NANOS;
        long previous = this.burstWindow.get();
        if (previous != window && this.burstWindow.compareAndSet(previous, window)) {
            this.globalBursts.set(0);
            this.chunkBursts.clear();
        }
        if (this.globalBursts.incrementAndGet() > MAX_BURSTS_PER_TICK) {
            return false;
        }
        long chunkKey = (((long) (center.getBlockX() >> 4)) << 32) ^ ((center.getBlockZ() >> 4) & 0xFFFFFFFFL)
                ^ ((long) center.getWorld().getUID().hashCode() << 16);
        AtomicInteger count = this.chunkBursts.computeIfAbsent(chunkKey, ignored -> new AtomicInteger());
        return count.incrementAndGet() <= MAX_BURSTS_PER_CHUNK_PER_TICK;
    }

    private static Particle.DustOptions[] collectDustOptions(FireworkMeta meta) {
        List<Color> colors = new ArrayList<>();
        for (FireworkEffect effect : meta.getEffects()) {
            colors.addAll(effect.getColors());
        }
        if (colors.isEmpty()) {
            return new Particle.DustOptions[0];
        }
        Particle.DustOptions[] palette = new Particle.DustOptions[colors.size()];
        for (int i = 0; i < colors.size(); i++) {
            palette[i] = new Particle.DustOptions(colors.get(i), 1.35f);
        }
        return palette;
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
        Particle.DustOptions[] palette = collectDustOptions(meta);
        if (palette.length == 0) return;
        var center = rocket.getLocation();
        if (!allowBurst(center)) return;
        World world = center.getWorld();
        int shown = 0;
        for (var viewer : rocket.getTrackedBy()) {
            if (shown >= MAX_VIEWERS_PER_BURST) break;
            if (!Bukkit.isOwnedByCurrentRegion(viewer) || !viewer.isValid() || !world.equals(viewer.getWorld())
                    || viewer.getLocation().distanceSquared(center) > 4096) continue;
            shown++;
            double angle = Math.toRadians(viewer.getYaw());
            double xStep = -Math.cos(angle) * .22, zStep = -Math.sin(angle) * .22;
            int index = 0;
            for (int g = 0; g < GLYPHS.length; g++) for (int row = 0; row < GLYPHS[g].length; row++) {
                String bits = GLYPHS[g][row];
                for (int col = 0; col < bits.length(); col++) if (bits.charAt(col) == '#') {
                    double x = g * 17 + col - 33;
                    viewer.spawnParticle(Particle.DUST, center.getX() + x * xStep, center.getY() + (7 - row) * .22,
                            center.getZ() + x * zStep, 1, 0, 0, 0, 0, palette[index++ % palette.length]);
                }
            }
        }
    }
}
