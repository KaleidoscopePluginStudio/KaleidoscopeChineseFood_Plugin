package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.FirecrackerEffects;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.entity.player.Player;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.World;
import org.bukkit.inventory.EquipmentSlot;

public final class FirecrackerItemBehavior extends GuardedBlockItemBehavior {
    private final FirecrackerProjectiles projectiles;

    public FirecrackerItemBehavior(FirecrackerProjectiles projectiles) {
        super(Key.of(FirecrackerEffects.ID));
        this.projectiles = projectiles;
    }

    @Override
    public InteractionResult use(World world, Player player, InteractionHand hand) {
        if (player == null) return InteractionResult.FAIL;
        EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        return projectiles.launch((org.bukkit.entity.Player) player.platformPlayer(), player.minecraftPlayer(), slot)
                ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.FAIL;
    }
}
