package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;
import org.bukkit.*;
import java.util.*;

public final class StrawBedStructure {
    public static final String ID="kaleidoscope_chinesefood:straw_bed";
    private record Pos(UUID world,int x,int y,int z){}
    private static final ThreadLocal<Set<Pos>> EDITING=ThreadLocal.withInitial(HashSet::new);
    private StrawBedStructure(){}
    public static boolean known(Location at){return at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)&&Bukkit.isOwnedByCurrentRegion(at);}
    public static boolean bed(ImmutableBlockState state){return state!=null&&state.owner().value().id().asString().equals(ID);}
    public static boolean head(ImmutableBlockState state){return state.get(state.<String>getProperty("part")).equals("head");}
    public static Direction facing(ImmutableBlockState state){return state.get(state.<Direction>getProperty("facing"));}
    public static Location other(Location at,ImmutableBlockState state){var facing=facing(state);int sign=head(state)?-1:1;return at.clone().add(sign*facing.stepX(),0,sign*facing.stepZ());}
    private static Pos key(Location at){return new Pos(at.getWorld().getUID(),at.getBlockX(),at.getBlockY(),at.getBlockZ());}
    public static boolean editing(Location at){return EDITING.get().contains(key(at));}
    public static AutoCloseable edit(Location first,Location second){var previous=EDITING.get();var next=new HashSet<>(previous);next.add(key(first));next.add(key(second));EDITING.set(next);return ()->{if(previous.isEmpty())EDITING.remove();else EDITING.set(previous);};}
    public static boolean pair(ImmutableBlockState first,ImmutableBlockState second){return bed(first)&&bed(second)&&head(first)!=head(second)&&facing(first)==facing(second);}
    public static ImmutableBlockState state(Location at){return known(at)?CraftEngineBlocks.getCustomBlockState(at.getBlock()):null;}
    public static boolean intact(Location at,ImmutableBlockState state){return bed(state)&&known(at)&&pair(state,state(other(at,state)));}
    public static void remove(Location at,ImmutableBlockState state,boolean otherDrop){
        var other=other(at,state);if(!known(at)||!known(other)||!pair(state,state(other)))return;
        try(var scope=edit(at,other)){
            // The original loot belongs to the head, including when mining the foot removes its partner.
            var paired=state(other);CraftEngineBlocks.remove(other.getBlock(),null,false,otherDrop&&head(paired),false);
        }catch(RuntimeException error){throw error;}catch(Exception error){throw new IllegalStateException(error);}
    }
    public static void consume(Location at){
        var state=state(at);if(!intact(at,state))return;var other=other(at,state);
        try(var scope=edit(at,other)){CraftEngineBlocks.remove(at.getBlock(),null,false,false,false);CraftEngineBlocks.remove(other.getBlock(),null,false,false,false);}
        catch(RuntimeException error){throw error;}catch(Exception error){throw new IllegalStateException(error);}
        at.getWorld().playSound(at,Sound.BLOCK_GRASS_BREAK,SoundCategory.BLOCKS,.9f,1);
    }
    public static double[][] boxes(ImmutableBlockState state){
        if(!head(state))return new double[][]{{0,0,0,16,4,16}};
        return switch(facing(state)){
            case NORTH->new double[][]{{0,0,8,16,4,16},{0,0,0,16,5,8}};
            case SOUTH->new double[][]{{0,0,0,16,4,8},{0,0,8,16,5,16}};
            case EAST->new double[][]{{0,0,0,8,4,16},{8,0,0,16,5,16}};
            case WEST->new double[][]{{8,0,0,16,4,16},{0,0,0,8,5,16}};
            default->throw new IllegalStateException("Non-horizontal straw bed");
        };
    }
}
