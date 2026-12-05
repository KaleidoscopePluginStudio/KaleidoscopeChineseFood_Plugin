package ict.minesunshineone.chinesefood.block;

import org.bukkit.*;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** One particle packet per source batch, never one task or entity per spark. */
public final class FirecrackerEffects {
    public static final String ID="kaleidoscope_chinesefood:firecracker";
    public record Burst(int count,double x,double y,double z,double speed,double height,boolean spark,boolean secondColor){}
    private static final Particle.DustOptions[] COLORS={dust(255,0,0),dust(255,128,0),dust(255,255,0),dust(0,255,0),dust(0,255,255),dust(0,0,255),dust(128,0,255),dust(255,0,255)};
    private static Particle.DustOptions dust(int red,int green,int blue){return new Particle.DustOptions(Color.fromRGB(red,green,blue),1);}
    private static Burst dust(int count,double x,double y,double z,double speed){return new Burst(count,x,y,z,speed,0,false,false);}
    private static Burst spark(int count,double x,double y,double z,double speed,double height){return new Burst(count,x,y,z,speed,height,true,false);}
    private static final List<List<Burst>> PATTERNS=List.of(
        List.of(dust(50,.3,.3,.3,.1),spark(24,.3,.3,.3,.1,0)),
        List.of(dust(70,.7,.7,.7,.18),spark(30,.7,.7,.7,.18,0)),
        List.of(dust(45,.2,.6,.2,.12),spark(18,.2,.6,.2,.12,0)),
        List.of(dust(35,.35,.35,.35,.08),new Burst(28,.5,.5,.5,.12,.4,false,true),spark(24,.4,.4,.4,.1,.2)),
        List.of(dust(22,.6,.2,0,.12),dust(22,0,.2,.6,.12),dust(22,-.6,.2,0,.12),dust(22,0,.2,-.6,.12),spark(14,.4,.2,.4,.12,0)));
    private FirecrackerEffects(){}
    public static List<Burst> pattern(int type){return PATTERNS.get(type);}
    public static void fuse(Location center){var level=center.getWorld();var random=ThreadLocalRandom.current();for(int i=0;i<2;i++)level.spawnParticle(Particle.FLAME,center.clone().add((random.nextDouble()-.5)*.05,.1,(random.nextDouble()-.5)*.05),0,0,.05,0,1);level.spawnParticle(Particle.SMOKE,center.clone().add((random.nextDouble()-.5)*.03,.18,(random.nextDouble()-.5)*.03),0,0,.03,0,1);}
    public static void explode(Location center){
        var random=ThreadLocalRandom.current();var color=COLORS[random.nextInt(COLORS.length)];var type=random.nextInt(5);var other=type==3?COLORS[random.nextInt(COLORS.length)]:color;
        center.getWorld().playSound(center,Sound.ENTITY_GENERIC_EXPLODE,SoundCategory.BLOCKS,1,1);
        for(var batch:pattern(type))center.getWorld().spawnParticle(batch.spark?Particle.FIREWORK:Particle.DUST,center.clone().add(0,batch.height,0),batch.count,batch.x,batch.y,batch.z,batch.speed,batch.spark?null:batch.secondColor?other:color);
    }
}
