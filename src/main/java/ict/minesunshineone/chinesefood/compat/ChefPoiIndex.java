package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.bootstrap.ChefRegistry;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import org.bukkit.*;
import java.lang.invoke.*;
import java.util.*;
import java.util.function.Predicate;

/** Repairs missing stove records without invalidating sections or resetting existing POI tickets. */
final class ChefPoiIndex {
    private final MethodHandle chunk,sections,maybeHas,state,position,manager,type,add;
    ChefPoiIndex(){try{
        var lookup=MethodHandles.publicLookup();var level=Class.forName("net.minecraft.world.level.Level");var access=Class.forName("net.minecraft.world.level.chunk.ChunkAccess");var section=Class.forName("net.minecraft.world.level.chunk.LevelChunkSection");var pos=Class.forName("net.minecraft.core.BlockPos");var poi=Class.forName("net.minecraft.world.entity.ai.village.poi.PoiManager");
        chunk=lookup.unreflect(level.getMethod("getChunk",int.class,int.class));sections=lookup.unreflect(access.getMethod("getSections"));maybeHas=lookup.unreflect(section.getMethod("maybeHas",Predicate.class));state=lookup.unreflect(section.getMethod("getBlockState",int.class,int.class,int.class));position=lookup.unreflectConstructor(pos.getConstructor(int.class,int.class,int.class));manager=lookup.unreflect(Class.forName("net.minecraft.server.level.ServerLevel").getMethod("getPoiManager"));type=lookup.unreflect(poi.getMethod("getType",pos));add=lookup.unreflect(poi.getMethod("add",pos,Class.forName("net.minecraft.core.Holder")));
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Native Chef POI index bindings changed",error);}}
    int repair(World world,int x,int z,Set<Object> stoves){
        if(stoves.isEmpty()||!Bukkit.isOwnedByCurrentRegion(world,x,z)||!world.isChunkLoaded(x,z))return 0;
        try{
            Object level=BukkitAdaptor.adapt(world).minecraftWorld(),poi=manager.invoke(level);Object[] all=(Object[])sections.invoke(chunk.invoke(level,x,z));Predicate<Object> wanted=stoves::contains;int repaired=0;
            for(int i=0;i<all.length;i++){
                Object section=all[i];if(!(boolean)maybeHas.invoke(section,wanted))continue;
                for(int dy=0;dy<16;dy++)for(int dz=0;dz<16;dz++)for(int dx=0;dx<16;dx++){
                    if(!stoves.contains(state.invoke(section,dx,dy,dz)))continue;
                    Object pos=position.invoke((x<<4)+dx,world.getMinHeight()+(i<<4)+dy,(z<<4)+dz);
                    if(((Optional<?>)type.invoke(poi,pos)).isEmpty()){add.invoke(poi,pos,ChefRegistry.stove);repaired++;}
                }
            }
            return repaired;
        }catch(Throwable error){throw new IllegalStateException("Cannot repair Chef stove POIs at "+world.getName()+" "+x+","+z,error);}
    }
}
