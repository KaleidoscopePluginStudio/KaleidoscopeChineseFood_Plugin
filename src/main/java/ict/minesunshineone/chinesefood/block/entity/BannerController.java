package ict.minesunshineone.chinesefood.block.entity;

import ict.minesunshineone.chinesefood.block.BannerGroups;
import ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay;
import net.kyori.adventure.text.Component;
import net.kaleidoscope.lib.ui.input.MenuInput;
import net.kaleidoscope.lib.ui.input.SignTextPrompt;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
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
    public void content(String text,boolean glowing){if(text.length()>WallText.MAX_UNITS)throw new IllegalArgumentException("Banner text too long");this.text=WallText.limit(text,WallText.MAX_UNITS);this.glowing=glowing;changed();}
    private void changed(){revision++;blockEntity.world.blockEntityChanged(blockEntity.pos);render();}
    protected void render(){
        if(!valid())return;if(!owner.equals(pos())||text.isBlank()){display.publish(null,new Vector3f(),0,false);return;}
        var content=Component.text(WallText.limit(text,maxChars())).font(Key.key("kaleidoscope_chinesefood:couplet_font")).color(TextColor.color(glowing?15789004:0));
        float angle=switch(facing()){case SOUTH->0;case WEST->90;case NORTH->180;case EAST->270;default->throw new IllegalStateException("Banner facing");};
        float x=((width-1)*8f+switch(width){case 1->-.5f;case 2->19;default->38.9f;})*.018f;
        var offset=new Vector3f(x,-.2f,-.48f).rotateY(-(float)Math.toRadians(angle));display.publish(content,offset,angle,glowing);
    }
    public void edit(Player actor) { edit(actor, false); }

    public void edit(Player actor, boolean quick) {
        if (!allowed(actor)) return;
        long expected = revision;
        int limit = maxChars();
        Location target = location();
        if (quick && SignTextPrompt.tryOpen(plugin, actor, text, value -> {
            String joined = value.replace("\n", "");
            if (joined.codePointCount(0, joined.length()) > limit) {
                actor.sendActionBar(Component.text("文字过长，最多 " + limit + " 个字"));
                return;
            }
            SafeScheduler.runRegion(plugin, target, () -> {
                if (expected == revision && allowed(actor)) submit(actor, joined);
            });
        })) return;
        MenuInput.requestText(
                actor,
                editorTitle(),
                "最多 " + limit + " 个字符",
                WallText.limit(text, limit),
                limit * 2,
                value -> SafeScheduler.runRegion(plugin, target, () -> {
                    if (expected == revision && allowed(actor)) submit(actor, value);
                }),
                () -> { });
    }
    protected boolean allowed(Player actor){return BannerGroups.allowed(actor,this);}
    protected int maxChars(){return width*4;}
    protected String editorTitle(){return "编辑横批";}
    protected String storageId(){return BannerGroups.ID;}
    protected String sizeKey(){return "width";}
    protected boolean validOwner(BlockPos master,int count){var step=facing().counterClockWise();int dx=pos().x()-master.x(),dz=pos().z()-master.z(),index=dx*step.stepX()+dz*step.stepZ();return master.y()==pos().y()&&index>=0&&index<count&&dx==index*step.stepX()&&dz==index*step.stepZ();}
    protected void refresh(){var behavior=blockEntity.blockState.behavior().getFirst(ict.minesunshineone.chinesefood.block.behavior.BannerBehavior.class);if(behavior!=null)behavior.refresh(location(),blockEntity.blockState);}
    public boolean submit(Player actor,String input){
        if(!allowed(actor)||input==null||input.length()>WallText.MAX_UNITS)return false;
        content(WallText.limit(input,maxChars()),glowing);
        return true;
    }
    @Override public boolean hasElement(){return true;}
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer){consumer.accept(display);}
    @Override public void onLoad(){removed=unloaded=false;display.activate();render();refresh();}
    @Override public void onUnload(){unloaded=true;display.deactivate();}
    @Override public void onRemove(){removed=true;display.deactivate();}
    @Override public void preBlockStateChange(ImmutableBlockState state){if(valid())render();}
    @Override public void saveCustomData(CompoundTag tag){var data=new CompoundTag();data.putInt("version",1);data.putInt("owner_x",owner.x());data.putInt("owner_y",owner.y());data.putInt("owner_z",owner.z());data.putInt(sizeKey(),width);data.putString("text",text);data.putBoolean("glowing",glowing);tag.put(storageId(),data);}
    @Override public void loadCustomData(CompoundTag tag){var data=tag.getCompound(storageId());if(data==null)return;int count=data.getInt(sizeKey(),1);var master=new BlockPos(data.getInt("owner_x",pos().x()),data.getInt("owner_y",pos().y()),data.getInt("owner_z",pos().z()));String value=data.getString("text","");
        if(data.getInt("version",1)!=1||count<1||count>3||!validOwner(master,count)||value.length()>WallText.MAX_UNITS)throw new IllegalArgumentException("Invalid saved wall-text group");
        owner=master;width=count;text=WallText.limit(value,WallText.MAX_UNITS);glowing=data.getBoolean("glowing",false);revision++;
    }
}
