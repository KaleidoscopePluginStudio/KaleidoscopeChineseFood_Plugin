package ict.minesunshineone.chinesefood.block;

import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.chinesefood.block.entity.BannerController;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.*;
import org.bukkit.block.BlockSupport;
import org.bukkit.entity.Player;
import java.util.*;

public final class BannerGroups {
    public static final String ID="kaleidoscope_chinesefood:horizontal_banner";
    private BannerGroups(){}
    public static boolean known(Location at){return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at);}
    public static boolean banner(ImmutableBlockState state){return state!=null&&state.owner().value().id().asString().equals(ID);}
    public static BannerController controller(Location at){if(!known(at)||!banner(CraftEngineBlocks.getCustomBlockState(at.getBlock())))return null;var entity=BukkitAdaptor.adapt(at.getWorld()).storageWorld().getBlockEntityAtIfLoaded(new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ()),true);return entity==null?null:entity.controller.get(BannerController.class,0);}
    public static Location offset(Location at,Direction direction,int count){return at.clone().add(direction.stepX()*count,direction.stepY()*count,direction.stepZ()*count);}
    public static List<BannerController> members(BannerController member){var origin=member.location();var owner=member.owner();var at=new Location(origin.getWorld(),owner.x(),owner.y(),owner.z());var result=new ArrayList<BannerController>();
        for(int i=0;i<member.width();i++){var current=controller(offset(at,member.facing().counterClockWise(),i));if(current==null||!current.valid()||!current.owner().equals(owner)||current.width()!=member.width()||current.facing()!=member.facing())return List.of();result.add(current);}return result;}
    public static Location missingMember(BannerController member){var owner=member.owner();var at=new Location(member.location().getWorld(),owner.x(),owner.y(),owner.z());for(int i=0;i<member.width();i++){var next=offset(at,member.facing().counterClockWise(),i);if(!known(next))return next;}return null;}
    public static boolean supports(Location at,Direction facing){var wall=offset(at,facing.opposite(),1);return known(wall)&&wall.getBlock().getBlockData().isFaceSturdy(DirectionUtils.toBlockFace(facing),BlockSupport.FULL);}
    public static boolean allowed(Player actor,BannerController owner){if(!owner.valid()||!owner.pos().equals(owner.owner())||!Bukkit.isOwnedByCurrentRegion(actor)||!actor.isValid()||actor.isDead()||actor.getGameMode()==GameMode.SPECTATOR||actor.getWorld()!=owner.location().getWorld()||actor.getLocation().distanceSquared(owner.location().add(.5,.5,.5))>64)return false;var list=members(owner);if(list.isEmpty())return false;for(var member:list)if(!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,member.location()))return false;return true;}
    private static List<BannerController> adjacent(Location at,Direction facing,Direction side){var next=offset(at,side,1);if(!known(next))return null;var member=controller(next);if(member==null||member.facing()!=facing||member.width()==3)return List.of();var result=members(member);return result.isEmpty()?null:result;}
    public static boolean canJoin(Location at,Direction facing){var left=adjacent(at,facing,facing.clockWise());var right=adjacent(at,facing,facing.counterClockWise());return left!=null&&right!=null&&left.size()+right.size()+1<=3;}
    public static boolean join(BannerController added,Player actor){var at=added.location();var facing=added.facing();var left=adjacent(at,facing,facing.clockWise());var right=adjacent(at,facing,facing.counterClockWise());if(left==null||right==null||left.size()+right.size()+1>3)return false;
        var all=new ArrayList<BannerController>();all.addAll(left);all.add(added);all.addAll(right);for(var entry:all)if(!entry.valid()||!BukkitCraftEngine.instance().antiGriefProvider().test(actor,Flag.INTERACT,entry.location()))return false;
        var master=all.getFirst();String text=left.isEmpty()?(right.isEmpty()?added.text():right.getFirst().text()):left.getFirst().text();boolean glow=left.isEmpty()?(right.isEmpty()?added.glowing():right.getFirst().glowing()):left.getFirst().glowing();
        for(var entry:all){entry.group(master.pos(),all.size());entry.content(entry==master?text:"",entry==master&&glow);}parts(all);return true;
    }
    private static void parts(List<BannerController> all){for(int i=0;i<all.size();i++){var member=all.get(i);var state=CraftEngineBlocks.getCustomBlockState(member.location().getBlock());String part=all.size()==1?"single":i==0?"left":i==all.size()-1?"right":"middle";if(!state.get(state.<String>getProperty("part")).equals(part))CraftEngineBlocks.place(member.location(),state.with(state.<String>getProperty("part"),part),false);}}
    public static void detach(BannerController clicked,boolean drops){var list=members(clicked);if(list.isEmpty())return;int index=list.indexOf(clicked);if(index<0)return;
        if(list.size()==3&&index==1){for(var member:list)if(member!=clicked)CraftEngineBlocks.remove(member.location().getBlock(),null,false,false,false);if(drops&&Boolean.TRUE.equals(clicked.location().getWorld().getGameRuleValue(GameRules.BLOCK_DROPS)))clicked.location().getWorld().dropItem(clicked.location().add(.5,.5,.5),SourceItems.create(ID,2));return;}
        var remaining=new ArrayList<>(list);remaining.remove(clicked);if(remaining.isEmpty())return;var old=list.getFirst();var master=remaining.getFirst();String text=old.text();boolean glow=old.glowing();for(var member:remaining){member.group(master.pos(),remaining.size());member.content(member==master?text:"",member==master&&glow);}parts(remaining);
    }
}
