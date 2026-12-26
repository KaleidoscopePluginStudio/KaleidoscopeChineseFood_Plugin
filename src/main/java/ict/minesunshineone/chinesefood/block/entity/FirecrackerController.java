package ict.minesunshineone.chinesefood.block.entity;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import ict.minesunshineone.chinesefood.block.FirecrackerEffects;
import net.momirealms.craftengine.bukkit.api.*;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.core.block.entity.*;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelAccessorProxy;
import org.bukkit.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class FirecrackerController extends BlockEntityController {
    private final JavaPlugin plugin;private int fuse=-1;private boolean loaded;
    public FirecrackerController(BlockEntity entity,JavaPlugin plugin){super(entity);this.plugin=plugin;}
    public Location location(){return new Location((World)blockEntity.world.world().platformWorld(),blockEntity.pos.x(),blockEntity.pos.y(),blockEntity.pos.z());}
    private boolean valid(){return loaded&&plugin.isEnabled()&&blockEntity.world!=null&&Bukkit.isOwnedByCurrentRegion(location());}
    public int fuse(){return fuse;}
    private void changed(){blockEntity.world.blockEntityChanged(blockEntity.pos);}
    private void schedule(){LevelAccessorProxy.INSTANCE.scheduleTick$0(BukkitAdaptor.adapt(location().getWorld()).minecraftWorld(),LocationUtils.toBlockPos(blockEntity.pos),BlockStateUtils.getBlockOwner(blockEntity.blockState.customBlockState().minecraftState()),1);}
    public boolean ignite(){if(!ItemPolicy.special(FirecrackerEffects.ID)||!valid()||fuse!=-1)return false;fuse=30;changed();location().getWorld().playSound(location().add(.5,.5,.5),Sound.ENTITY_CREEPER_PRIMED,SoundCategory.BLOCKS,1,1);schedule();return true;}
    public void tick(){if(!valid()||fuse<=0)return;fuse--;changed();var center=location().add(.5,.5,.5);FirecrackerEffects.fuse(center);if(fuse==0){fuse=-1;var block=location().getBlock();CraftEngineBlocks.remove(block,null,false,false,false);FirecrackerEffects.explode(center);}else schedule();}
    @Override public void onLoad(){loaded=true;if(fuse>0)schedule();}
    @Override public void onUnload(){loaded=false;}
    @Override public void onRemove(){loaded=false;}
    @Override public void saveCustomData(CompoundTag tag){var data=new CompoundTag();data.putInt("version",1);data.putInt("fuse",fuse);tag.put(FirecrackerEffects.ID,data);}
    @Override public void loadCustomData(CompoundTag tag){var data=tag.getCompound(FirecrackerEffects.ID);if(data==null)return;int value=data.getInt("fuse",-1);if(data.getInt("version",1)!=1||value< -1||value>30)throw new IllegalArgumentException("Invalid saved firecracker fuse");fuse=value;}
    public static FirecrackerController at(Location at){if(!at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)||!Bukkit.isOwnedByCurrentRegion(at))return null;var state=CraftEngineBlocks.getCustomBlockState(at.getBlock());if(state==null||!state.owner().value().id().asString().equals(FirecrackerEffects.ID))return null;var entity=BukkitAdaptor.adapt(at.getWorld()).storageWorld().getBlockEntityAtIfLoaded(new BlockPos(at.getBlockX(),at.getBlockY(),at.getBlockZ()),true);return entity==null?null:entity.controller.get(FirecrackerController.class,0);}
}
