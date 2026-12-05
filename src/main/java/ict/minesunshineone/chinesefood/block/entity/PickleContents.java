package ict.minesunshineone.chinesefood.block.entity;

import java.util.*;

/** Original renderer always draws ten pieces per occupied slot, even when that slot holds only one. */
public final class PickleContents {
    public record Piece(int slot, float x, float y, float z, float rotation, float scale) { }
    private PickleContents() { }
    public static List<Piece> layout(int x, int y, int z, boolean[] occupied) {
        if (occupied.length != 4) throw new IllegalArgumentException("Pickle jar requires four slots");
        int seed = (y + z * 31) * 31 + x;
        var result = new ArrayList<Piece>(); var random = new Random();
        for (int slot = 0; slot < 4; slot++) {
            if (!occupied[slot]) continue;
            random.setSeed(seed + slot * 200L);
            for (int index = 0; index < 10; index++) {
                float radius = random.nextFloat() * .15f, angle = random.nextFloat() * (float) Math.PI * 2;
                result.add(new Piece(slot, radius * (float) Math.cos(angle), .2f + slot * .1f + random.nextFloat() * .03f, radius * (float) Math.sin(angle),
                        random.nextFloat() * 360, .28f + random.nextFloat() * .05f));
            }
        }
        return List.copyOf(result);
    }
}
