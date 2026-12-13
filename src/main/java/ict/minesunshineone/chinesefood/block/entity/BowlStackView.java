package ict.minesunshineone.chinesefood.block.entity;

import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;

/** Complete rack model. Water affects the carrier, never the inventory or the helper item. */
public record BowlStackView(Direction facing, boolean wooden, int count) {
    static final int CAPACITY = 3;

    public BowlStackView {
        if (count < 0 || count > CAPACITY) throw new IllegalArgumentException("Invalid bowl count: " + count);
    }

    /** Only old custom packs mirror the inventory in a block property. Never read it back as inventory. */
    public static ImmutableBlockState withInventoryCount(ImmutableBlockState state, int count) {
        var legacyCount = state.<Integer>getProperty("bowl_count");
        return legacyCount == null ? state : state.with(legacyCount, count);
    }

    static BowlStackView from(ImmutableBlockState state, int count) {
        return new BowlStackView(state.get(state.<Direction>getProperty("facing")),
                state.get(state.<Boolean>getProperty("is_wooden")), count);
    }

    static int signal(int count) {
        return Math.min(count * 5, 15);
    }

    String model() {
        return "show:kaleidoscope_chinesefood/bowl_stack/" + (wooden ? "wood_" : "ceramic_") + count;
    }

    // The legacy renderer used entity yaw; ItemDisplaySlots uses a zero-yaw entity and a left rotation.
    float rotationY() {
        int yaw = switch (facing) {
            case NORTH -> 180;
            case EAST -> 270;
            case SOUTH -> 0;
            case WEST -> 90;
            default -> throw new IllegalArgumentException("Non-horizontal bowl rack facing: " + facing);
        };
        return (float) Math.toRadians(-yaw);
    }
}
