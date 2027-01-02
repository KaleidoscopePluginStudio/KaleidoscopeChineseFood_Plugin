package ict.minesunshineone.chinesefood.compat;

/** One marker per nested water-spawn attempt. Worker threads only retain a primitive array,
 * not a plugin class, entity, world, ThreadLocal owner or a per-attempt close callback. */
final class SpawnSelection implements AutoCloseable {
    private static final int DEPTH = 0, MASK = 1;
    private final ThreadLocal<int[]> local = ThreadLocal.withInitial(() -> new int[2]);

    SpawnSelection enter() {
        int[] state = local.get();
        int depth = state[DEPTH]++;
        if (depth < Integer.SIZE) state[MASK] &= ~(1 << depth);
        return this;
    }

    void select(boolean selected) {
        int[] state = local.get();
        int depth = state[DEPTH];
        if (depth <= 0 || depth > Integer.SIZE) return;
        int bit = 1 << (depth - 1);
        if (selected) state[MASK] |= bit;
        else state[MASK] &= ~bit;
    }

    boolean consume() {
        int[] state = local.get();
        int depth = state[DEPTH];
        if (depth <= 0 || depth > Integer.SIZE) return false;
        int bit = 1 << (depth - 1);
        if ((state[MASK] & bit) == 0) return false;
        state[MASK] &= ~bit;
        return true;
    }

    @Override public void close() {
        int[] state = local.get();
        if (state[DEPTH] <= 0) return;
        int depth = --state[DEPTH];
        if (depth < Integer.SIZE) state[MASK] &= ~(1 << depth);
    }

    void clear() { local.remove(); }
}
