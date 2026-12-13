package ict.minesunshineone.chinesefood.block.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Scales pickle jar visual pieces per slot (<=16 total across 4 slots) to bound client Display entity count. */
public final class PickleContents {
    public static final int SLOTS = 4;
    public static final int MAX_PIECES_PER_SLOT = 4;
    public static final int MAX_PIECES = SLOTS * MAX_PIECES_PER_SLOT;

    public record Piece(int slot, float x, float y, float z, float rotation, float scale) { }

    private PickleContents() { }

    public static int piecesForCount(int count) {
        if (count <= 0) {
            return 0;
        }
        return switch (count) {
            case 1 -> 2;
            case 2 -> 3;
            default -> MAX_PIECES_PER_SLOT;
        };
    }

    public static List<Piece> layout(int x, int y, int z, int[] counts) {
        if (counts.length != SLOTS) {
            throw new IllegalArgumentException("Pickle jar requires four slots");
        }
        int seed = (y + z * 31) * 31 + x;
        List<Piece> result = new ArrayList<>(MAX_PIECES);
        Random random = new Random();
        for (int slot = 0; slot < SLOTS; slot++) {
            int pieces = piecesForCount(counts[slot]);
            if (pieces <= 0) {
                continue;
            }
            random.setSeed(seed + slot * 200L);
            for (int index = 0; index < pieces; index++) {
                float radius = random.nextFloat() * 0.15f;
                float angle = random.nextFloat() * (float) Math.PI * 2;
                result.add(new Piece(
                        slot,
                        radius * (float) Math.cos(angle),
                        0.2f + slot * 0.1f + random.nextFloat() * 0.03f,
                        radius * (float) Math.sin(angle),
                        random.nextFloat() * 360.0f,
                        0.32f + random.nextFloat() * 0.05f));
            }
        }
        return List.copyOf(result);
    }
}
