package ict.minesunshineone.chinesefood.item;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

final class MooncakeClock {
    private static final NamespacedKey PRIMARY = NamespacedKey.minecraft("overworld");

    private MooncakeClock() { }

    static long time(World actorWorld) {
        // 1.21.1's DerivedLevelData reads the overworld day time even under a fixed sky.
        // On 26.3 a world's default clock may be independent (End) or absent (Nether).
        World primary = Bukkit.getWorld(PRIMARY);
        return (primary == null ? actorWorld : primary).getFullTime();
    }
}
