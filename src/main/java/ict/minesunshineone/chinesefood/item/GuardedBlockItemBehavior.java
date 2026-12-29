package ict.minesunshineone.chinesefood.item;

import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;

/** Keep the state computed by the block, never a stack count supplied by the item. */
public class GuardedBlockItemBehavior extends net.kaleidoscope.lib.block.GuardedBlockItemBehavior {
    public GuardedBlockItemBehavior(Key id) {
        this(id, id);
    }

    public GuardedBlockItemBehavior(Key item, Key block) {
        super(item, block);
    }

    @Override
    protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        return state;
    }
}
