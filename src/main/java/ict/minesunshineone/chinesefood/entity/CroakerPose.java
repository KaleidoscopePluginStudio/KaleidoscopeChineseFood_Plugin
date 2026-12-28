package ict.minesunshineone.chinesefood.entity;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Source CodModel tail and YellowCroakerRenderer sway/flop, on the prepared XY-flipped mesh. */
final class CroakerPose {
    record Frame(Quaternionf body,Quaternionf tail,Vector3f bodyOffset,Vector3f tailOffset){}
    static Frame at(float yaw,int age,boolean water,int death){
        float wave=(float)Math.sin(.6f*age);var body=new Quaternionf().rotateY((float)Math.toRadians(180-yaw));
        if(death>0)body.rotateZ((float)(Math.min(1,Math.sqrt(Math.max(0,(death-1)/20f*1.6f)))*Math.PI/2));
        body.rotateY((float)Math.toRadians(4.3f*wave));var offset=new Vector3f();
        if(!water){body.transform(new Vector3f(.1f,.1f,-.1f),offset);body.rotateZ((float)Math.PI/2);}
        offset.add(body.transform(new Vector3f(0,1.501f-1.5f,0)));
        var tail=new Quaternionf(body).rotateY((water?1:1.5f)*.45f*wave);
        var tailOffset = body.transform(new Vector3f(0, .125f, .4375f)).add(offset);
        // Cancel ItemDisplay's half turn only on the meshes, not on the tail joint.
        body.rotateY((float) Math.PI);
        tail.rotateY((float) Math.PI);
        return new Frame(body, tail, offset, tailOffset);
    }
}
