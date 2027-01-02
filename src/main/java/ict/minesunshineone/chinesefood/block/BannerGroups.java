package ict.minesunshineone.chinesefood.block;

import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.StructureNeighbors;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.kaleidoscope.lib.item.Items;
import ict.minesunshineone.chinesefood.block.entity.BannerController;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.block.BlockSupport;
import org.bukkit.entity.Player;
import java.util.*;

public final class BannerGroups {
    public static final String ID="kaleidoscope_chinesefood:horizontal_banner";
    private static final ThreadLocal<Boolean> DETACHING = new ThreadLocal<>();
    private BannerGroups(){}
    public static boolean known(Location at){return BlockControllers.owned(at);}
    public static boolean banner(ImmutableBlockState state){return state!=null&&state.owner().value().id().asString().equals(ID);}
    public static BannerController controller(Location at) {
        if (!BlockControllers.owned(at) || !banner(CraftEngineBlocks.getCustomBlockState(at.getBlock()))) return null;
        return BlockControllers.interactive(at, BannerController.class);
    }
    public static Location offset(Location at, Direction direction, int count) {
        return StructureNeighbors.offset(at, direction, count);
    }

    private static List<Location> positions(BannerController member) {
        var at = BlockControllers.location(member.location().getWorld(), member.owner());
        var step = member.facing().counterClockWise();
        var positions = new ArrayList<Location>(member.width());
        for (int i = 0; i < member.width(); i++) positions.add(offset(at, step, i));
        return positions;
    }

    public static List<BannerController> members(BannerController member) {
        var result = StructureNeighbors.snapshot(positions(member), BannerGroups::known, BannerGroups::controller);
        if (result == null) return List.of();
        for (var current : result) {
            if (current == null || !current.valid() || !current.owner().equals(member.owner())
                    || current.width() != member.width() || current.facing() != member.facing()) return List.of();
        }
        return result;
    }

    public static Location missingMember(BannerController member) {
        for (Location at : positions(member)) if (!known(at)) return at;
        return null;
    }
    public static boolean supports(Location at,Direction facing){var wall=offset(at,facing.opposite(),1);return known(wall)&&wall.getBlock().getBlockData().isFaceSturdy(DirectionUtils.toBlockFace(facing),BlockSupport.FULL);}
    public static boolean allowed(Player actor,BannerController owner){return allowedMembers(actor,owner,members(owner));}
    static boolean allowedMembers(Player actor,BannerController owner,List<? extends BannerController> list){
        if(!owner.valid()||!owner.pos().equals(owner.owner())||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR||actor.getWorld()!=owner.location().getWorld()||actor.getLocation().distanceSquared(owner.location().add(.5,.5,.5))>64||list.isEmpty())return false;
        for(var member:list)if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,member.location()))return false;
        return true;
    }
    private static List<BannerController> adjacent(Location at,Direction facing,Direction side){var next=offset(at,side,1);if(!known(next))return null;var member=controller(next);if(member==null||member.facing()!=facing||member.width()==3)return List.of();var result=members(member);return result.isEmpty()?null:result;}
    private record Join(List<BannerController> left, List<BannerController> right) { }

    private static Join neighbors(Location at, Direction facing) {
        var sides = StructureNeighbors.sides(facing);
        var groups = StructureNeighbors.snapshot(sides, side -> known(offset(at, side, 1)),
                side -> adjacent(at, facing, side));
        if (groups == null || groups.contains(null)) return null;
        var left = groups.getFirst();
        var right = groups.getLast();
        return left.size() + right.size() < 3 ? new Join(left, right) : null;
    }

    public static boolean canJoin(Location at, Direction facing) { return neighbors(at, facing) != null; }

    public static boolean join(BannerController added, Player actor) {
        var at = added.location();
        var facing = added.facing();
        var join = neighbors(at, facing);
        if (join == null || !supports(at, facing)) return false;
        var all = new ArrayList<>(join.left());
        all.add(added);
        all.addAll(join.right());
        for (var entry : all) {
            if (!entry.valid() || !Bukkit.isOwnedByCurrentRegion(actor) || actor.getWorld() != at.getWorld()
                    || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, entry.location())) return false;
        }
        if (!Bukkit.isOwnedByCurrentRegion(actor) || actor.getWorld() != at.getWorld() || controller(at) != added
                || !supports(at, facing) || !join.equals(neighbors(at, facing))) return false;
        var master = all.getFirst();
        var source = !join.left().isEmpty() ? master : join.right().isEmpty() ? added : join.right().getFirst();
        String text = source.text();
        boolean glow = source.glowing();
        // Do not publish group metadata until all part states have committed.
        try {
            parts(all);
        } catch (StructurePlacement.Rejected rejected) {
            return false;
        }
        for (var entry : all) {
            entry.group(master.pos(), all.size());
            entry.content(entry == master ? text : "", entry == master && glow);
        }
        return true;
    }

    private static void parts(List<BannerController> all) {
        var changes = new ArrayList<StructurePlacement.Cell>();
        for (int i = 0; i < all.size(); i++) {
            var at = all.get(i).location();
            if (!known(at)) throw new StructurePlacement.Rejected();
            var state = CraftEngineBlocks.getCustomBlockState(at.getBlock());
            if (!banner(state)) throw new StructurePlacement.Rejected();
            String part = all.size() == 1 ? "single" : i == 0 ? "left" : i == all.size() - 1 ? "right" : "middle";
            var property = state.<String>getProperty("part");
            if (!part.equals(state.get(property))) changes.add(new StructurePlacement.Cell(at, state.with(property, part)));
        }
        StructurePlacement.parts(changes, i -> {
            var cell = changes.get(i);
            return CraftEngineBlocks.place(cell.at(), cell.state(), false);
        });
    }

    private static boolean covers(BannerController member, Location at) {
        var step = member.facing().counterClockWise();
        int dx = at.getBlockX() - member.owner().x();
        int dz = at.getBlockZ() - member.owner().z();
        int index = dx * step.stepX() + dz * step.stepZ();
        return at.getBlockY() == member.owner().y()
                && index >= 0 && index < member.width()
                && dx == index * step.stepX() && dz == index * step.stepZ();
    }

    public static void detach(BannerController clicked, boolean drops) {
        var list = members(clicked);
        int index = list.indexOf(clicked);
        if (index < 0) return;
        boolean outer = !Boolean.TRUE.equals(DETACHING.get());
        if (outer) DETACHING.set(Boolean.TRUE);
        try {
            if (list.size() == 3 && index == 1) {
                for (var member : list) if (member != clicked) CraftEngineBlocks.remove(member.location().getBlock(), null, false, false, false);
                if (drops && net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(clicked.location().getWorld())) {
                    var drop = Items.create(ID, 2);
                    if (drop != null) clicked.location().getWorld().dropItem(clicked.location().add(.5, .5, .5), drop);
                }
                return;
            }
            var remaining = new ArrayList<>(list);
            remaining.remove(clicked);
            if (remaining.isEmpty()) return;
            var old = list.getFirst();
            var master = remaining.getFirst();
            String text = old.text();
            boolean glow = old.glowing();
            try {
                parts(remaining);
            } catch (StructurePlacement.Rejected rejected) {
                return;
            }
            for (var member : remaining) {
                member.group(master.pos(), remaining.size());
                member.content(member == master ? text : "", member == master && glow);
            }
        } finally {
            if (outer) DETACHING.remove();
        }
    }

    public static void onMemberRemoved(Location removedAt, Direction facing) {
        if (Boolean.TRUE.equals(DETACHING.get()) || !known(removedAt)
                || banner(CraftEngineBlocks.getCustomBlockState(removedAt.getBlock()))) {
            return;
        }
        BannerController seed = null;
        for (Direction side : StructureNeighbors.sides(facing)) {
            var candidate = controller(offset(removedAt, side, 1));
            if (candidate != null && candidate.facing() == facing && covers(candidate, removedAt)) {
                seed = candidate;
                break;
            }
        }
        if (seed == null) return;
        var owner = seed.owner();
        int width = seed.width();
        var step = facing.counterClockWise();
        int dx = removedAt.getBlockX() - owner.x();
        int dz = removedAt.getBlockZ() - owner.z();
        int removedIndex = dx * step.stepX() + dz * step.stepZ();
        var base = BlockControllers.location(removedAt.getWorld(), owner);
        var surviving = new ArrayList<BannerController>(width);
        for (int i = 0; i < width; i++) {
            if (i == removedIndex) continue;
            var pos = offset(base, step, i);
            if (!known(pos)) return;
            var current = controller(pos);
            if (current != null && current.valid() && current.owner().equals(owner)
                    && current.width() == width && current.facing() == facing) {
                surviving.add(current);
            }
        }
        if (surviving.isEmpty()) return;
        DETACHING.set(Boolean.TRUE);
        try {
            if (width == 3 && removedIndex == 1) {
                boolean dropLoot = net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(removedAt.getWorld());
                for (var member : surviving) {
                    CraftEngineBlocks.remove(member.location().getBlock(), null, false, dropLoot, false);
                }
                return;
            }
            var master = surviving.getFirst();
            String text = removedIndex > 0 ? master.text() : "";
            boolean glow = removedIndex > 0 && master.glowing();
            try {
                parts(surviving);
            } catch (StructurePlacement.Rejected rejected) {
                return;
            }
            for (var member : surviving) {
                member.group(master.pos(), surviving.size());
                member.content(member == master ? text : "", member == master && glow);
            }
        } finally {
            DETACHING.remove();
        }
    }
}
