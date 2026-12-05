package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.invoke.*;
import java.util.*;
import java.util.function.*;

/** Adds a distinct weighted candidate without changing vanilla pools or global registries. */
public final class CroakerSpawns implements AutoCloseable {
    private final Object entry,weighted;
    private final Object[] oceans;
    private final MethodHandle biome,isBiome,unwrap,of;
    private final Map<Object,Object> pools=new WeakHashMap<>();
    private final ThreadLocal<boolean[]> selected=new ThreadLocal<>();
    private final CroakerSpawnHooks hooks;
    private volatile boolean closed;
    public final Function<Object[],Object> poolCallback=this::pool;
    public final Supplier<AutoCloseable> scopeCallback=this::scope;
    public final Consumer<Object> selectCallback=this::select;
    public final Consumer<Object> createCallback=this::created;
    public final Predicate<Object[]> membershipCallback=this::member;

    public CroakerSpawns(JavaPlugin plugin){
        try{
            var lookup=MethodHandles.publicLookup();var list=Class.forName("net.minecraft.util.random.WeightedList");var holder=Class.forName("net.minecraft.core.Holder");var id=Class.forName("net.minecraft.resources.Identifier");var type=Class.forName("net.minecraft.world.entity.EntityType");var count=Class.forName("net.minecraft.util.valueproviders.IntProvider");
            Object range=Class.forName("net.minecraft.util.valueproviders.UniformInt").getMethod("of",int.class,int.class).invoke(null,3,6);
            entry=Class.forName("net.minecraft.world.level.biome.MobSpawnSettings$SpawnerData").getConstructor(type,count).newInstance(Class.forName("net.minecraft.world.entity.EntityTypes").getField("COD").get(null),range);
            weighted=Class.forName("net.minecraft.util.random.Weighted").getConstructor(Object.class,int.class).newInstance(entry,10);
            biome=lookup.findVirtual(Class.forName("net.minecraft.world.level.Level"),"getBiome",MethodType.methodType(holder,Class.forName("net.minecraft.core.BlockPos")));
            isBiome=lookup.findVirtual(holder,"is",MethodType.methodType(boolean.class,id));
            oceans=new Object[3];String[] names={"ocean","cold_ocean","lukewarm_ocean"};for(int i=0;i<names.length;i++)oceans[i]=id.getMethod("parse",String.class).invoke(null,"minecraft:"+names[i]);
            unwrap=lookup.findVirtual(list,"unwrap",MethodType.methodType(List.class));of=lookup.findStatic(list,"of",MethodType.methodType(list,List.class));
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native croaker spawn pool signatures changed",error);}
        hooks=new CroakerSpawnHooks(plugin.getName());
    }
    public boolean active(){return !closed;}
    private void select(Object value){var state=selected.get();if(state!=null)state[0]=value==entry;}
    private boolean member(Object[] args){return args[0]!=entry||ocean(args[1],args[2]);}
    private Object pool(Object[] args){
        Object original=args[2];if(closed)return original;
        if(!ocean(args[0],args[1]))return original;
        try{
            synchronized(pools){Object cached=pools.get(original);if(cached!=null)return cached;var entries=new ArrayList<Object>((List<?>)unwrap.invoke(original));for(Object value:entries)if(value==weighted)return original;entries.add(weighted);Object result=of.invoke(entries);pools.put(original,result);return result;}
        }catch(Throwable error){throw new IllegalStateException("Cannot extend native croaker spawn pool",error);}
    }
    private boolean ocean(Object level,Object pos){try{Object holder=biome.invoke(level,pos);for(Object id:oceans)if((boolean)isBiome.invoke(holder,id))return true;return false;}catch(Throwable error){throw new IllegalStateException("Cannot inspect croaker spawn biome",error);}}
    private AutoCloseable scope(){boolean[] previous=selected.get();selected.set(new boolean[1]);return ()->{if(previous==null)selected.remove();else selected.set(previous);};}
    private void created(Object raw){
        boolean[] state=selected.get();if(closed||state==null||!state[0]||raw==null)return;state[0]=false;
        if(raw.getClass().getName().equals("net.minecraft.world.entity.animal.fish.Cod"))EntityProxy.INSTANCE.getBukkitEntity(raw).getPersistentDataContainer().set(YellowCroakers.MARK,PersistentDataType.INTEGER,1);
    }
    @Override public void close(){if(closed)return;closed=true;selected.remove();synchronized(pools){pools.clear();}hooks.close();}
}
