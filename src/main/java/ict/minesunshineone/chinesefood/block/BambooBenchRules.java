package ict.minesunshineone.chinesefood.block;

import net.kaleidoscope.lib.block.StructureNeighbors;

public final class BambooBenchRules {
    private BambooBenchRules() { }
    public static int position(boolean negative, boolean positive) { return StructureNeighbors.position(negative, positive); }
    public static double[][] boxes(String facing, int position) {
        if (position < 0 || position > 3) throw new IllegalArgumentException("Invalid bench position");
        if ((facing.equals("south") || facing.equals("west")) && position % 2 == 1) position = 4 - position;
        double minZ = position == 1 || position == 2 ? 0 : 2;
        double maxZ = position == 2 || position == 3 ? 16 : 14;
        double[][] boxes = {{2, 0, minZ, 14, 8, maxZ}, {2, 8, minZ, 3, 19, maxZ}};
        for (int i = 0; i < boxes.length; i++) {
            double[] b = boxes[i];
            boxes[i] = switch (facing) {
                case "east" -> b;
                case "south" -> new double[]{16-b[5], b[1], b[0], 16-b[2], b[4], b[3]};
                case "west" -> new double[]{16-b[3], b[1], 16-b[5], 16-b[0], b[4], 16-b[2]};
                case "north" -> new double[]{b[2], b[1], 16-b[3], b[5], b[4], 16-b[0]};
                default -> throw new IllegalArgumentException("Invalid bench facing");
            };
        }
        return boxes;
    }
}
