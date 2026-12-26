package ict.minesunshineone.chinesefood.block.entity;

/** The source checks before decrementing: a reset of ten waits ten ticks, then pulls on the next. */
public final class BowlPullClock {
    private int remaining;
    private boolean checking = true;
    public boolean due() {
        if (!checking) return false;
        if (remaining > 0) { remaining--; return false; }
        remaining = 10; return true;
    }
    public void noContainer() { checking = false; }
    public boolean isChecking() { return checking; }
    public void belowChanged() { checking = true; remaining = 0; }
    public int remaining() { return remaining; }
    public void restore(int ticks) {
        if (ticks < 0 || ticks > 10) throw new IllegalArgumentException("Invalid bowl rack cooldown");
        remaining = ticks; checking = true;
    }
}
