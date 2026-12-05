package ict.minesunshineone.chinesefood.item;

public final class MooncakeRules {
    private MooncakeRules() { }
    public enum Action { ADD, TAKE, PASS }
    public static Action action(int count, boolean holdingMooncake, boolean offhandEmpty) {
        if (count < 0 || count > 4) throw new IllegalArgumentException("Invalid mooncake stack state");
        if (holdingMooncake && count < 4) return Action.ADD;
        return offhandEmpty ? Action.TAKE : Action.PASS;
    }
    public static boolean daytime(long time) { long dayTime = time % 24000; return dayTime >= 0 && dayTime < 12000; }
}
