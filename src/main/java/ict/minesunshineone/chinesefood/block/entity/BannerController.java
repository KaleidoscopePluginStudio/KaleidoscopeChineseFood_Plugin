package ict.minesunshineone.chinesefood.block.entity;

import ict.minesunshineone.chinesefood.block.BannerGroups;
import ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.*;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.key.Key;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Vector3f;
import java.time.Duration;
import java.util.function.Consumer;

public class BannerController extends BlockEntityController {
    protected final JavaPlugin plugin;protected final BannerTextDisplay display;
    private BlockPos owner;private int width=1;private String text="";private boolean glowing,removed,unloaded,dropAllowed=true;private long revision,breakRevision;
    public BannerController(BlockEntity entity,JavaPlugin plugin){super(entity);this.plugin=plugin;owner=entity.pos;display=new BannerTextDisplay(plugin,entity.pos);}
    public Location location(){return new Location((World)blockEntity.world.world().platformWorld(),blockEntity.pos.x(),blockEntity.pos.y(),blockEntity.pos.z());}
    public BlockPos pos(){return blockEntity.pos;}
    public BlockPos owner(){return owner;}
    public int width(){return width;}
    public String text(){return text;}
    public boolean glowing(){return glowing;}
    public boolean dropAllowed(){return dropAllowed;}
    public void drops(boolean value){dropAllowed=value;long token=++breakRevision;org.bukkit.Bukkit.getRegionScheduler().run(plugin,location(),task->{if(valid()&&token==breakRevision)dropAllowed=true;});}
    public Direction facing(){return blockEntity.blockState.get(blockEntity.blockState.<Direction>getProperty("facing"));}
    public boolean valid(){return plugin.isEnabled()&&!removed&&!unloaded&&blockEntity.world!=null&&BannerGroups.known(location());}
    public void group(BlockPos owner,int width){if(width<1||width>3)throw new IllegalArgumentException("Banner width");this.owner=owner;this.width=width;changed();}
    public void content(String text,boolean glowing){if(text.length()>2048)throw new IllegalArgumentException("Banner text too long");this.text=text;this.glowing=glowing;changed();}
    private void changed(){revision++;blockEntity.world.blockEntityChanged(blockEntity.pos);render();}
    protected void render(){
        if(!valid())return;if(!owner.equals(pos())||text.isBlank()){display.publish(null,new Vector3f(),0,false);return;}
        int length=Math.min(text.length(),width*4);if(length>0&&Character.isHighSurrogate(text.charAt(length-1)))length--;
        var content=Component.text(text.substring(0,length)).font(Key.key("kaleidoscope_chinesefood:couplet_font")).color(TextColor.color(glowing?15789004:0));
        float angle=switch(facing()){case SOUTH->0;case WEST->90;case NORTH->180;case EAST->270;default->throw new IllegalStateException("Banner facing");};
        float x=((width-1)*8f+switch(width){case 1->-.5f;case 2->19;default->38.9f;})*.018f;
        var offset=new Vector3f(x,-.2f,-.48f).rotateY(-(float)Math.toRadians(angle));display.publish(content,offset,angle,glowing);
    }
    public void edit(Player actor){
        if(!allowed(actor))return;long expected=revision;int limit=maxChars();
        var options=ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(2)).build();
        var confirm=DialogAction.customClick((response,audience)->{
            if(audience!=actor)return;String value=response.getText("value");if(value==null)return;
            actor.getScheduler().run(plugin,task->{if(expected==revision&&allowed(actor))submit(actor,value);},null);
        },options);
        actor.showDialog(Dialog.create(builder->builder.empty().base(DialogBase.builder(Component.text(editorTitle()))
            .canCloseWithEscape(true).inputs(java.util.List.of(DialogInput.text("value",Component.text("最多 "+limit+" 个字符"))
                .initial(text.substring(0,Math.min(text.length(),limit))).maxLength(limit).build())).build())
            .type(DialogType.confirmation(ActionButton.create(Component.text("确认"),null,100,confirm),ActionButton.create(Component.text("取消"),null,100,null)))));
    }
    protected boolean allowed(Player actor){return BannerGroups.allowed(actor,this);}
    protected int maxChars(){return width*4;}
    protected String editorTitle(){return "编辑横批";}
    protected String storageId(){return BannerGroups.ID;}
    protected String sizeKey(){return "width";}
    protected boolean validOwner(BlockPos master,int count){var step=facing().counterClockWise();int dx=pos().x()-master.x(),dz=pos().z()-master.z(),index=dx*step.stepX()+dz*step.stepZ();return master.y()==pos().y()&&index>=0&&index<count&&dx==index*step.stepX()&&dz==index*step.stepZ();}
    protected void refresh(){var behavior=blockEntity.blockState.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.BannerBehavior.class);if(behavior!=null)behavior.refresh(location(),blockEntity.blockState);}
    public boolean submit(Player actor,String input){if(!allowed(actor)||input==null||input.length()>2048)return false;String safe=input.replace("\r","").replace("\n","");int max=maxChars();if(safe.length()>max)safe=safe.substring(0,max);if(!safe.isEmpty()&&Character.isHighSurrogate(safe.charAt(safe.length()-1)))safe=safe.substring(0,safe.length()-1);content(safe,glowing);return true;}
    @Override public boolean hasElement(){return true;}
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer){consumer.accept(display);}
    @Override public void onLoad(){removed=unloaded=false;display.activate();render();refresh();}
    @Override public void onUnload(){unloaded=true;display.deactivate();}
    @Override public void onRemove(){removed=true;display.deactivate();}
    @Override public void preBlockStateChange(ImmutableBlockState state){if(valid())render();}
    @Override public void saveCustomData(CompoundTag tag){var data=new CompoundTag();data.putInt("version",1);data.putInt("owner_x",owner.x());data.putInt("owner_y",owner.y());data.putInt("owner_z",owner.z());data.putInt(sizeKey(),width);data.putString("text",text);data.putBoolean("glowing",glowing);tag.put(storageId(),data);}
    @Override public void loadCustomData(CompoundTag tag){var data=tag.getCompound(storageId());if(data==null)return;int count=data.getInt(sizeKey(),1);var master=new BlockPos(data.getInt("owner_x",pos().x()),data.getInt("owner_y",pos().y()),data.getInt("owner_z",pos().z()));String value=data.getString("text","");
        if(data.getInt("version",1)!=1||count<1||count>3||!validOwner(master,count)||value.length()>2048)throw new IllegalArgumentException("Invalid saved wall-text group");
        owner=master;width=count;text=value;glowing=data.getBoolean("glowing",false);revision++;
    }
}
