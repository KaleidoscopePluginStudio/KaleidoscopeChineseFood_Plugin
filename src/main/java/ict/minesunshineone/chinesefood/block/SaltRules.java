package ict.minesunshineone.chinesefood.block;
public final class SaltRules {
    private SaltRules(){}
    public static double[][] boxes(int count,String facing){
        double[][] boxes=switch(count){
            case 0->new double[][]{{6,0,6,10,7,10}};
            case 1->new double[][]{{3,0,6,13,7,10}};
            case 2->new double[][]{{3,0,3,13,7,7},{6,0,7,10,7,13}};
            case 3->new double[][]{{3,0,3,13,7,13}};
            default->throw new IllegalArgumentException("Invalid salt count");};
        for(int i=0;i<boxes.length;i++){double[] b=boxes[i];boxes[i]=switch(facing){
            case "north"->b;case "east"->new double[]{16-b[5],b[1],b[0],16-b[2],b[4],b[3]};
            case "south"->new double[]{16-b[3],b[1],16-b[5],16-b[0],b[4],16-b[2]};
            case "west"->new double[]{b[2],b[1],16-b[3],b[5],b[4],16-b[0]};
            default->throw new IllegalArgumentException("Invalid salt facing");};}
        return boxes;
    }
}
