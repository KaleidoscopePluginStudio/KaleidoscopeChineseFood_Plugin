package ict.minesunshineone.chinesefood.item;

import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;

public final class GuardedBlockItemBehavior extends net.kaleidoscope.lib.block.GuardedBlockItemBehavior {
    public GuardedBlockItemBehavior(Key id) {
        super(id, id);
    }

    @Override
    protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        return state;
    }
}
