package ict.minesunshineone.chinesefood.block.entity;

import ict.minesunshineone.chinesefood.block.CoupletGroups;
import ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.world.BlockPos;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Vector3f;
import java.util.*;

public final class CoupletController extends BannerController {
    public CoupletController(BlockEntity entity,JavaPlugin plugin){super(entity,plugin);}
    @Override protected boolean allowed(Player actor){return CoupletGroups.allowed(actor,this);}
    @Override protected int maxChars(){return width()>=3?13:7;}
    @Override protected String editorTitle(){return "编辑春联";}
    @Override protected String storageId(){return CoupletGroups.ID;}
    @Override protected String sizeKey(){return "height";}
    @Override protected boolean validOwner(BlockPos master,int count){return master.x()==pos().x()&&master.z()==pos().z()&&pos().y()>=master.y()&&pos().y()-master.y()<count;}
    @Override protected void refresh(){var behavior=blockEntity.blockState.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.CoupletBehavior.class);if(behavior!=null)behavior.refresh(location(),blockEntity.blockState);}
    @Override protected void render(){
        if(!valid())return;if(!owner().equals(pos())||text().isBlank()){display.publish(List.of());return;}
        int length=Math.min(text().length(),maxChars());if(length>0&&Character.isHighSurrogate(text().charAt(length-1)))length--;
        float angle=switch(facing()){case SOUTH->0;case WEST->90;case NORTH->180;case EAST->270;default->throw new IllegalStateException("Couplet facing");};
        float first=(width()>=3?-54.5f:-26.5f)-length*11f/2;var labels=new ArrayList<BannerTextDisplay.Label>(length);
        for(int i=0;i<length;i++){char value=text().charAt(i);if(value==' ')continue;var content=Component.text(String.valueOf(value)).font(Key.key("kaleidoscope_chinesefood:couplet_font")).color(TextColor.color(glowing()?15789004:0));
            // Native 26.3 text origin is (1-width/2, -9), at display scale 0.72 * 0.025.
            var offset=new Vector3f(-.8f*.018f,-(first+i*11f+9)*.018f,-.48f).rotateY(-(float)Math.toRadians(angle));labels.add(new BannerTextDisplay.Label(content,offset.x,offset.y,offset.z,angle,glowing()));}
        display.publish(labels);
    }
}
