package ict.minesunshineone.chinesefood.entity;

import java.util.Random;
import java.util.UUID;

/** UUID-seeded source rise speed and client spin, kept separate from world access. */
public final class LanternMotion {
    public final double riseSpeed;
    private final Random seeded;
    private boolean initialized,spinning;
    private int phase;
    private float target,speed,yaw;
    public LanternMotion(UUID id){seeded=new Random(id.getMostSignificantBits()^id.getLeastSignificantBits());riseSpeed=.1+seeded.nextDouble()*.07;}
    private float nextSpeed(){float magnitude=.25f+seeded.nextFloat()*1.05f;return seeded.nextBoolean()?magnitude:-magnitude;}
    private void phase(){phase=spinning?60+seeded.nextInt(181):30+seeded.nextInt(151);target=spinning?nextSpeed():0;}
    public float spin(){if(!initialized){initialized=true;spinning=seeded.nextBoolean();phase();}if(--phase<=0){spinning=!spinning;phase();}speed+=(target-speed)*.05f;yaw+=speed;return yaw;}
    public static double accelerate(double velocity,double riseSpeed){return velocity<riseSpeed?velocity+.008:velocity;}
}
