package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.core.util.Direction;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.*;

public final class FuRules {
    private FuRules(){}
    public static String model(Direction facing,BlockData backing,int kind){
        if(kind==1&&backing instanceof Door door){
            return door(facing,DirectionUtils.toDirection(door.getFacing()),door.isOpen(),door.getHinge()==Door.Hinge.LEFT);
        }
        if(kind==2&&backing instanceof TrapDoor door){
            return trap(facing,DirectionUtils.toDirection(door.getFacing()),door.isOpen(),door.getHalf()==Bisected.Half.BOTTOM);
        }
        return "normal";
    }
    public static String door(Direction facing,Direction backing,boolean open,boolean left){boolean back=facing==backing;if(!open)return back?"door_back":"normal";if(back)left=!left;return left?"left_open":"right_open";}
    public static String trap(Direction facing,Direction backing,boolean open,boolean bottom){return open?(facing==backing?"door_back":"normal"):(bottom?"trapdoor_bottom_open":"trapdoor_top_open");}
    public static double[][] boxes(String mode,Direction facing){
        double[] b=switch(mode){
            case "normal","door_back"->new double[]{0,0,15.9,16,16,16};
            case "left_open"->new double[]{13,0,15.9,16,16,16};
            case "right_open"->new double[]{0,0,15.9,3,16,16};
            case "trapdoor_bottom_open"->new double[]{0,0,15.9,16,3,16};
            case "trapdoor_top_open"->new double[]{0,13,15.9,16,16,16};
            default->throw new IllegalArgumentException("Invalid Fu state");};
        return new double[][]{switch(facing){
            case NORTH->b;case EAST->new double[]{16-b[5],b[1],b[0],16-b[2],b[4],b[3]};
            case SOUTH->new double[]{16-b[3],b[1],16-b[5],16-b[0],b[4],16-b[2]};
            case WEST->new double[]{b[2],b[1],16-b[3],b[5],b[4],16-b[0]};default->throw new IllegalArgumentException("Invalid Fu facing");}};
    }
}
