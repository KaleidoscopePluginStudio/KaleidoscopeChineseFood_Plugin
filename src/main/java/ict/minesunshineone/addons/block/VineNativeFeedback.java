package ict.minesunshineone.addons.block;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** The source berry vines share native drops, picking feedback and growing-plant shearing. */
final class VineNativeFeedback {
    private VineNativeFeedback() { }

    static void harvested(Object rawLevel, Object rawPos, Player actor, Object rawReplacement, List<ItemStack> drops) {
        Level level = (Level) rawLevel;
        BlockPos pos = (BlockPos) rawPos;
        for (ItemStack drop : drops) {
            if (drop != null && !drop.isEmpty()) {
                Block.popResource(level, pos, CraftItemStack.asNMSCopy(drop));
            }
        }
        float pitch = 0.8f + level.getRandom().nextFloat() * (1.2f - 0.8f);
        level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1.0f, pitch);
        changed(level, pos, actor, (BlockState) rawReplacement);
    }

    static void beforeShear(Player actor, Object rawPos, ItemStack shears) {
        CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(
                (ServerPlayer) BukkitAdaptor.adapt(actor).minecraftEntity(),
                (BlockPos) rawPos,
                CraftItemStack.asNMSCopy(shears)
        );
    }

    static void sheared(Object rawLevel, Object rawPos, Player actor, Object rawReplacement, Object rawVisualBefore) {
        // The Nether carriers can predict this sound in the stock client. Dream berries use a
        // sugar-cane carrier, so its acting player still needs the server cue.
        Level level = (Level) rawLevel;
        BlockPos pos = (BlockPos) rawPos;
        BlockState visualBefore = (BlockState) rawVisualBefore;
        boolean predicts = visualBefore.getBlock() instanceof GrowingPlantHeadBlock head && !head.isMaxAge(visualBefore);
        Entity except = predicts ? (Entity) BukkitAdaptor.adapt(actor).minecraftEntity() : null;
        level.playSound(except, pos, SoundEvents.GROWING_PLANT_CROP, SoundSource.BLOCKS, 1.0f, 1.0f);
        changed(level, pos, actor, (BlockState) rawReplacement);
    }

    private static void changed(Level level, BlockPos pos, Player actor, BlockState replacement) {
        Entity entity = actor == null ? null : (Entity) BukkitAdaptor.adapt(actor).minecraftEntity();
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(entity, replacement));
    }
}
