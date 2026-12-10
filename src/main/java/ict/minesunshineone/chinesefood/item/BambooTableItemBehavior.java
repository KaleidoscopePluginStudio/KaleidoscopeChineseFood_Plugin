package ict.minesunshineone.chinesefood.item;

import ict.minesunshineone.chinesefood.block.BambooTableRules;
import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import java.util.List;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.item.behavior.BlockItemBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.entity.player.Player;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.CollisionGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.CollisionContextProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.BlockState;
import org.bukkit.inventory.ItemStack;

public final class BambooTableItemBehavior extends BlockItemBehavior {
    private record Placement(BlockPlaceContext context, ItemStack held, Location playerLocation) { }

    private static final ThreadLocal<Placement> ACTIVE = new ThreadLocal<>();

    private static final class Rejected extends RuntimeException { }

    public BambooTableItemBehavior() {
        super(Key.of(BambooTableStructure.ID));
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Location anchor = new Location((World) context.getLevel().platformWorld(), pos.x(), pos.y(), pos.z());
        if (!BambooTableStructure.known(anchor)) {
            return InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        if (player != null && !Bukkit.isOwnedByCurrentRegion((org.bukkit.entity.Player) player.platformPlayer())) {
            return InteractionResult.FAIL;
        }
        Placement previous = ACTIVE.get();
        ACTIVE.set(new Placement(
                context,
                ItemStackUtils.getBukkitStack(context.getItem().minecraftItem()).clone(),
                player == null ? null : ((org.bukkit.entity.Player) player.platformPlayer()).getLocation()));
        try (AutoCloseable scope = BambooTableStructure.placement(anchor)) {
            return super.place(context);
        } catch (Rejected denied) {
            return InteractionResult.FAIL;
        } catch (RuntimeException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("Cannot close table placement scope", error);
        } finally {
            if (previous == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(previous);
            }
        }
    }

    @Override
    protected ImmutableBlockState updateBlockStateProperties(ImmutableBlockState state, Item item) {
        ImmutableBlockState next = super.updateBlockStateProperties(state, item);
        return next.with(next.<String>getProperty("part"), "right_bottom");
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, ImmutableBlockState state) {
        return fits(context, state) && super.canPlace(context, state);
    }

    private boolean fits(BlockPlaceContext context, ImmutableBlockState state) {
        return fits(context, state, true) && fits(context, state, false);
    }

    private boolean fits(BlockPlaceContext context, ImmutableBlockState state, boolean permissions) {
        BlockPos p = context.getClickedPos();
        Location anchor = new Location((World) context.getLevel().platformWorld(), p.x(), p.y(), p.z());
        Player player = context.getPlayer();
        if (player != null && !Bukkit.isOwnedByCurrentRegion((org.bukkit.entity.Player) player.platformPlayer())) {
            return false;
        }
        Placement active = ACTIVE.get();
        if (player != null && active != null) {
            org.bukkit.entity.Player actor = (org.bukkit.entity.Player) player.platformPlayer();
            if (actor.getWorld() != anchor.getWorld()
                    || actor.getLocation().distanceSquared(active.playerLocation()) != 0
                    || player.getItemInHand(context.getHand()).minecraftItem() != context.getItem().minecraftItem()
                    || !ItemStackUtils.getBukkitStack(context.getItem().minecraftItem()).equals(active.held())) {
                return false;
            }
        }
        Object level = context.getLevel().minecraftWorld();
        WorldBorder bounds = anchor.getWorld().getWorldBorder();
        for (String part : BambooTableRules.PARTS) {
            if (player != null && (!Bukkit.isOwnedByCurrentRegion((org.bukkit.entity.Player) player.platformPlayer())
                    || ((org.bukkit.entity.Player) player.platformPlayer()).getWorld() != anchor.getWorld())) {
                return false;
            }
            Location target = BambooTableStructure.part(anchor, state, part);
            if (!BambooTableStructure.known(target)) {
                return false;
            }
            BlockPos pos = new BlockPos(target.getBlockX(), target.getBlockY(), target.getBlockZ());
            Object rawPos = LocationUtils.toBlockPos(pos);
            if (!bounds.isInside(target)
                    || !context.getLevel().getBlock(pos).canBeReplaced(context)
                    || !CollisionGetterProxy.INSTANCE.isUnobstructed(
                            level,
                            state.with(state.<String>getProperty("part"), part).customBlockState().minecraftState(),
                            rawPos,
                            CollisionContextProxy.INSTANCE.empty())) {
                return false;
            }
            if (player != null && (!CompatBridge.get().blocks().mayUseItemAtUp(
                    player.minecraftPlayer(), rawPos, context.getItem().minecraftItem())
                    || (permissions && !BukkitCraftEngine.instance().antiGriefProvider().test(
                            (org.bukkit.entity.Player) player.platformPlayer(), Flag.PLACE, target)))) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected boolean placeBlock(Location anchor, ImmutableBlockState state, List<BlockState> revert) {
        Placement active = ACTIVE.get();
        if (active == null) {
            throw new IllegalStateException("Table placement context is missing");
        }
        BlockPlaceContext context = active.context();
        if (!fits(context, state)) {
            throw new Rejected();
        }
        for (String part : BambooTableRules.PARTS) {
            if (!part.equals("right_bottom")) {
                revert.add(BambooTableStructure.part(anchor, state, part).getBlock().getState());
            }
        }
        try {
            if (!super.placeBlock(anchor, state, revert)) {
                throw new Rejected();
            }
            for (String part : BambooTableRules.PARTS) {
                if (!part.equals("right_bottom")) {
                    if (!CraftEngineBlocks.place(BambooTableStructure.part(anchor, state, part),
                            state.with(state.<String>getProperty("part"), part), false)) {
                        throw new Rejected();
                    }
                }
            }
            return true;
        } catch (RuntimeException failure) {
            for (BlockState previous : revert) {
                previous.update(true, false);
            }
            throw failure;
        }
    }
}
