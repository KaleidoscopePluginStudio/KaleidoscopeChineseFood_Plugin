package ict.minesunshineone.chinesefood.block;

import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.item.Items;
import ict.minesunshineone.chinesefood.block.entity.CoupletController;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import java.util.*;

public final class CoupletGroups {
    public static final String ID="kaleidoscope_chinesefood:couplet";
    private static final ThreadLocal<Boolean> DETACHING = new ThreadLocal<>();
    public record Plan(List<CoupletController> below,List<CoupletController> above){public boolean fresh(){return below.isEmpty()&&above.isEmpty();}}
    private CoupletGroups(){}
    public static boolean couplet(ImmutableBlockState state){return state!=null&&state.owner().value().id().asString().equals(ID);}
    public static CoupletController controller(Location at) {
        if (!BlockControllers.owned(at) || !couplet(CraftEngineBlocks.getCustomBlockState(at.getBlock()))) return null;
        return BlockControllers.interactive(at, CoupletController.class);
    }
    private static List<Location> positions(CoupletController member) {
        var at = BlockControllers.location(member.location().getWorld(), member.owner());
        var positions = new ArrayList<Location>(member.width());
        for (int i = 0; i < member.width(); i++) positions.add(at.clone().add(0, i, 0));
        return positions;
    }
    public static Location missingMember(CoupletController member) {
        for (Location at : positions(member)) if (!BannerGroups.known(at)) return at;
        return null;
    }
    private static boolean covers(CoupletController member, Location at) {
        return at.getBlockX() == member.owner().x()
                && at.getBlockZ() == member.owner().z()
                && at.getBlockY() >= member.owner().y()
                && at.getBlockY() < member.owner().y() + member.width();
    }
    public static List<CoupletController> members(CoupletController member){var owner=member.owner();var at=new Location(member.location().getWorld(),owner.x(),owner.y(),owner.z());var result=new ArrayList<CoupletController>();for(int i=0;i<member.width();i++){var current=controller(at.clone().add(0,i,0));if(current==null||!current.valid()||!current.owner().equals(owner)||current.width()!=member.width()||current.facing()!=member.facing())return List.of();result.add(current);}return result;}
    private static List<CoupletController> adjacent(Location at,Direction facing,int dy){var target=at.clone().add(0,dy,0);if(!BannerGroups.known(target))return null;var member=controller(target);if(member==null||member.facing()!=facing||member.width()>=3)return List.of();var result=members(member);return result.isEmpty()?null:result;}
    public static Plan plan(Location at,Direction facing){var below=adjacent(at,facing,-1);var above=adjacent(at,facing,1);return below==null||above==null||below.size()+above.size()+1>3?null:new Plan(below,above);}
    public static boolean allowed(Player actor,CoupletController owner){if(!owner.valid()||!owner.pos().equals(owner.owner())||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR||actor.getWorld()!=owner.location().getWorld()||actor.getLocation().distanceSquared(owner.location().add(.5,.5,.5))>64)return false;var list=members(owner);if(list.isEmpty())return false;for(var entry:list)if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,entry.location()))return false;return true;}
    public static boolean join(CoupletController added,Player actor,boolean fresh){var plan=plan(added.location(),added.facing());if(plan==null||!fresh&&plan.fresh())return false;var all=new ArrayList<CoupletController>();String text="";boolean glow=false;
        if(fresh){var upper=controller(added.location().add(0,1,0));if(!plan.below.isEmpty()||upper==null||plan.above.size()!=1||plan.above.getFirst()!=upper)return false;all.add(added);all.add(upper);}else if(!plan.below.isEmpty()){all.addAll(plan.below);text=all.getFirst().text();glow=all.getFirst().glowing();all.add(added);}else{if(plan.above.isEmpty())return false;text=plan.above.getFirst().text();glow=plan.above.getFirst().glowing();all.add(added);all.addAll(plan.above);}
        for(var entry:all)if(!entry.valid()||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,entry.location()))return false;
        var master=all.getFirst();for(var entry:all){entry.group(master.pos(),all.size());entry.content(entry==master?text:"",entry==master&&glow);}parts(all);return true;
    }
    private static void parts(List<CoupletController> group){for(int index=0;index<group.size();index++){var member=group.get(index);var state=CraftEngineBlocks.getCustomBlockState(member.location().getBlock());String part=index==0?"lower":index==group.size()-1?"upper":"middle";if(!state.get(state.<String>getProperty("part")).equals(part))CraftEngineBlocks.place(member.location(),state.with(state.<String>getProperty("part"),part),false);}}
    public static void detach(CoupletController clicked,boolean drops,boolean removeClicked){
        var list=members(clicked);int index=list.indexOf(clicked);
        boolean outer = !Boolean.TRUE.equals(DETACHING.get());
        if (outer) DETACHING.set(Boolean.TRUE);
        try {
            if (index < 0) {
                if (removeClicked) CraftEngineBlocks.remove(clicked.location().getBlock(), null, false, false, false);
                if (drops && net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(clicked.location().getWorld())) {
                    var drop = Items.create(ID, 1);
                    if (drop != null) clicked.location().getWorld().dropItem(clicked.location().add(.5, .5, .5), drop);
                }
                return;
            }
            boolean all=list.size()<=2||list.size()==3&&index==1;int count=all?Math.max(1,list.size()-1):1;
            if(all){for(var entry:list)if(entry!=clicked)CraftEngineBlocks.remove(entry.location().getBlock(),null,false,false,false);}else{var old=list.getFirst();var remaining=new ArrayList<>(list);remaining.remove(clicked);var master=remaining.getFirst();String text=old.text();boolean glow=old.glowing();for(var entry:remaining){entry.group(master.pos(),remaining.size());entry.content(entry==master?text:"",entry==master&&glow);}parts(remaining);}
            if(removeClicked)CraftEngineBlocks.remove(clicked.location().getBlock(),null,false,false,false);
            if(drops&&net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(clicked.location().getWorld())){
                var drop=Items.create(ID,count);
                if(drop!=null)clicked.location().getWorld().dropItem(clicked.location().add(.5,.5,.5),drop);
            }
        } finally {
            if (outer) DETACHING.remove();
        }
    }
    public static void onMemberRemoved(Location removedAt, Direction facing) {
        if (Boolean.TRUE.equals(DETACHING.get()) || !BannerGroups.known(removedAt)
                || couplet(CraftEngineBlocks.getCustomBlockState(removedAt.getBlock()))) {
            return;
        }
        CoupletController seed = null;
        for (int dy : new int[] {-1, 1}) {
            var candidate = controller(removedAt.clone().add(0, dy, 0));
            if (candidate != null && candidate.facing() == facing && covers(candidate, removedAt)) {
                seed = candidate;
                break;
            }
        }
        if (seed == null) return;
        var owner = seed.owner();
        int width = seed.width();
        int removedIndex = removedAt.getBlockY() - owner.y();
        var base = BlockControllers.location(removedAt.getWorld(), owner);
        var surviving = new ArrayList<CoupletController>(width);
        for (int i = 0; i < width; i++) {
            if (i == removedIndex) continue;
            var pos = base.clone().add(0, i, 0);
            if (!BannerGroups.known(pos)) return;
            var current = controller(pos);
            if (current != null && current.valid() && current.owner().equals(owner)
                    && current.width() == width && current.facing() == facing) {
                surviving.add(current);
            }
        }
        if (surviving.isEmpty()) return;
        DETACHING.set(Boolean.TRUE);
        try {
            if (width <= 2 || (width == 3 && removedIndex == 1) || surviving.size() < 2) {
                for (var entry : surviving) {
                    CraftEngineBlocks.remove(entry.location().getBlock(), null, false, false, false);
                }
                if (net.kaleidoscope.lib.compat.GameRuleCompat.blockDrops(removedAt.getWorld())) {
                    var drop = Items.create(ID, surviving.size());
                    if (drop != null) removedAt.getWorld().dropItem(removedAt.clone().add(.5, .5, .5), drop);
                }
            } else {
                var master = surviving.getFirst();
                String text = removedIndex > 0 ? master.text() : "";
                boolean glow = removedIndex > 0 && master.glowing();
                for (var entry : surviving) {
                    entry.group(master.pos(), surviving.size());
                    entry.content(entry == master ? text : "", entry == master && glow);
                }
                parts(surviving);
            }
        } finally {
            DETACHING.remove();
        }
    }
}
