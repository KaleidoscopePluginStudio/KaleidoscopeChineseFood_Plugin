package ict.minesunshineone.chinesefood.compat;

/**
 * Single-class server-loader gate for zero-overhead LavaSwim @Advice short-circuiting
 * when no living entity on the server currently holds the lava_swim effect.
 */
public final class LavaSwimGate {
    public static volatile boolean active;

    private LavaSwimGate() { }
}
