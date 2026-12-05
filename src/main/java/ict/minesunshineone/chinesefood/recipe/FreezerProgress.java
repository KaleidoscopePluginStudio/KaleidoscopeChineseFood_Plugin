package ict.minesunshineone.chinesefood.recipe;

/** Progress belongs to the slot, as upstream; changing stack size recalculates its target without resetting it. */
public final class FreezerProgress {
    private final int[] progress, total;
    public FreezerProgress(boolean top) { progress = new int[top ? 36 : 54]; total = new int[progress.length]; }
    public int size() { return progress.length; }
    public int progress(int slot) { return progress[slot]; }
    public int total(int slot) { return total[slot]; }
    public static int required(int base, int count) {
        if (base < 1 || base > 53_566_000 || count < 1 || count > 99) throw new IllegalArgumentException("Invalid freezer processing time or count");
        return base + (count - 1) * 10;
    }
    public boolean advance(int slot, int base, int count) {
        total[slot] = required(base, count);
        if (progress[slot] >= total[slot]) return true;
        progress[slot]++; return false;
    }
    public void clear(int slot) { progress[slot] = total[slot] = 0; }
    public void restore(int slot, int value, int target) {
        if (value < 0 || value > 53_568_000 || target < 0 || target > 53_568_000) throw new IllegalArgumentException("Invalid saved freezer progress");
        progress[slot] = value; total[slot] = target;
    }
}
