package ict.minesunshineone.chinesefood.block;

import net.momirealms.craftengine.core.util.Direction;

public final class BambooEggRules {
    private BambooEggRules() {}
    public static double[][] boxes(int count, Direction facing) {
        double[][] boxes = switch (count) {
            case 1 -> new double[][]{{4,0,4,12,8,12}};
            case 2 -> new double[][]{{7,0,1,15,8,9},{1,0,7,9,8,15}};
            case 3 -> new double[][]{{0,0,6,16,8,15},{4,0,0,12,8,15}};
            case 4 -> new double[][]{{0,0,0,16,8,16}};
            default -> throw new IllegalArgumentException("Invalid bamboo egg count");
        };
        for (int i=0;i<boxes.length;i++) {
            double[] b=boxes[i];
            boxes[i]=switch(facing) {
                case NORTH -> b;
                case EAST -> new double[]{16-b[5],b[1],b[0],16-b[2],b[4],b[3]};
                case SOUTH -> new double[]{16-b[3],b[1],16-b[5],16-b[0],b[4],16-b[2]};
                case WEST -> new double[]{b[2],b[1],16-b[3],b[5],b[4],16-b[0]};
                default -> throw new IllegalArgumentException("Bamboo egg facing must be horizontal");
            };
        }
        return boxes;
    }
}
