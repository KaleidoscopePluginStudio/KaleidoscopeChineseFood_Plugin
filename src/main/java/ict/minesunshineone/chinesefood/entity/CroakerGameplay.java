package ict.minesunshineone.chinesefood.entity;

import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.invoke.*;
import java.util.function.*;

/** Reuses native pick transactions and the original bounded flock query; independent of model availability. */
public final class CroakerGameplay implements AutoCloseable {
    private static final String COD="net.minecraft.world.entity.animal.fish.Cod";
    private static final MethodHandle OWNED,LEADER,STOP;
    static{
        try{var lookup=MethodHandles.publicLookup();var entity=Class.forName("net.minecraft.world.entity.Entity");var fish=Class.forName("net.minecraft.world.entity.animal.fish.AbstractSchoolingFish");OWNED=lookup.findStatic(Class.forName("ca.spottedleaf.moonrise.common.util.TickThread"),"isTickThreadFor",MethodType.methodType(boolean.class,entity));LEADER=lookup.findGetter(fish,"leader",fish);STOP=lookup.findVirtual(fish,"stopFollowing",MethodType.methodType(void.class));}
        catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}
    }
    private final ThreadLocal<Boolean> school=new ThreadLocal<>();
    private final CroakerGameplayHooks hooks;
    private volatile boolean closed;
    public final Function<Object,Object> pickCallback=this::pick;
    public final Function<Object,AutoCloseable> schoolScopeCallback=this::scope;
    public final Predicate<Object> schoolCandidateCallback=this::candidate;
    public final Predicate<Object> schoolLeaderCallback=this::sameLeader;
    public CroakerGameplay(JavaPlugin plugin){hooks=new CroakerGameplayHooks(plugin.getName());}
    public boolean active(){return !closed;}
    public boolean filtering(){return !closed&&school.get()!=null;}
    private static boolean cod(Object raw){return raw!=null&&raw.getClass().getName().equals(COD);}
    private static boolean owned(Object raw){try{return (boolean)OWNED.invoke(raw);}catch(Throwable error){throw new IllegalStateException("Cannot test fish region ownership",error);}}
    private static boolean yellow(Object raw){return YellowCroakers.isYellow(EntityProxy.INSTANCE.getBukkitEntity(raw));}
    private static Object leader(Object raw){try{return LEADER.invoke(raw);}catch(Throwable error){throw new IllegalStateException("Cannot read native school leader",error);}}
    private Object pick(Object raw){
        if(closed||!cod(raw)||!owned(raw)||!yellow(raw))return null;
        Item result=Item.byId(Key.of(YellowCroakers.ID+"_spawn_egg"));return result==null||result.isEmpty()?Item.empty().minecraftItem():result.minecraftItem();
    }
    private AutoCloseable scope(Object raw){
        if(closed||!cod(raw)||!owned(raw))return null;boolean mark=yellow(raw);Object current=leader(raw);
        // Spawn-group links may have formed before the Bukkit natural-spawn marker was applied.
        if(cod(current)&&owned(current)&&mark!=yellow(current))try{STOP.invoke(raw);}catch(Throwable error){throw new IllegalStateException("Cannot detach a mixed fish school",error);}
        Boolean previous=school.get();school.set(mark);return ()->{if(previous==null)school.remove();else school.set(previous);};
    }
    private boolean candidate(Object raw){Boolean mark=school.get();return mark==null||!cod(raw)||owned(raw)&&yellow(raw)==mark;}
    private boolean sameLeader(Object raw){
        if(closed||!cod(raw))return true;if(!owned(raw))return false;Object current=leader(raw);return !cod(current)||owned(current)&&yellow(raw)==yellow(current);
    }
    @Override public void close(){if(closed)return;closed=true;school.remove();hooks.close();}
}
