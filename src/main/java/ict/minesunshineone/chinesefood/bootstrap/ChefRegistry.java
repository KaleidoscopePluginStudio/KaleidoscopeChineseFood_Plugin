package ict.minesunshineone.chinesefood.bootstrap;

import java.lang.reflect.*;
import java.util.*;
import java.util.function.Predicate;

/** Runs during datapack discovery, before worlds or client connections can use the new registry entries. */
public final class ChefRegistry {
    public static final String CHEF_ID="kaleidoscope_cookery:chef",STOVE_ID="kaleidoscope_cookery:stove",NAME="entity.kaleidoscope_chinesefood.source_chef";
    public static volatile Object chef,stove;
    public static volatile boolean ownsChef;
    private ChefRegistry(){}
    private static Class<?> type(String name)throws ClassNotFoundException{return Class.forName("net.minecraft."+name);}
    private static Object id(String value)throws ReflectiveOperationException{return type("resources.Identifier").getMethod("parse",String.class).invoke(null,value);}
    private static Object find(Object registry,String name)throws ReflectiveOperationException{
        var api=type("core.Registry");var found=(Optional<?>)api.getMethod("getOptional",type("resources.Identifier")).invoke(registry,id(name));if(found.isEmpty())return null;
        var key=(Optional<?>)api.getMethod("getResourceKey",Object.class).invoke(registry,found.get());return api.getMethod("getOrThrow",type("resources.ResourceKey")).invoke(registry,key.orElseThrow());
    }
    private static Object value(Object holder)throws ReflectiveOperationException{return type("core.Holder").getMethod("value").invoke(holder);}
    private static Object register(Object registry,String name,Object value)throws ReflectiveOperationException{
        Field frozen=null;for(Class<?> c=registry.getClass();c!=null&&frozen==null;c=c.getSuperclass())try{frozen=c.getDeclaredField("frozen");}catch(NoSuchFieldException ignored){}if(frozen==null)throw new NoSuchFieldException("Registry freeze state");frozen.setAccessible(true);boolean prior=frozen.getBoolean(registry);frozen.setBoolean(registry,false);
        try{var api=type("core.Registry");Object holder=api.getMethod("registerForHolder",api,type("resources.Identifier"),Object.class).invoke(null,registry,id(name),value);var bind=type("core.Holder$Reference").getDeclaredMethod("bindValue",Object.class);bind.setAccessible(true);bind.invoke(holder,value);return holder;}finally{frozen.setBoolean(registry,prior);}
    }
    public static synchronized void install(){try{
        var builtin=type("core.registries.BuiltInRegistries");Object pois=builtin.getField("POINT_OF_INTEREST_TYPE").get(null),professions=builtin.getField("VILLAGER_PROFESSION").get(null);
        stove=find(pois,STOVE_ID);if(stove==null)stove=register(pois,STOVE_ID,type("world.entity.ai.village.poi.PoiType").getConstructor(Set.class,int.class,int.class).newInstance(Set.of(),1,1));
        chef=find(professions,CHEF_ID);if(chef==null){
            Object butcher=value(Objects.requireNonNull(find(professions,"minecraft:butcher")));var fields=butcher.getClass().getRecordComponents();Class<?>[] signature=new Class<?>[fields.length];Object[] values=new Object[fields.length];for(int i=0;i<fields.length;i++){signature[i]=fields[i].getType();values[i]=fields[i].getAccessor().invoke(butcher);}
            var component=type("network.chat.Component");values[0]=component.getMethod("translatableWithFallback",String.class,String.class).invoke(null,NAME,"Chef");
            Object key=type("resources.ResourceKey").getMethod("create",type("resources.ResourceKey"),type("resources.Identifier")).invoke(null,type("core.registries.Registries").getField("POINT_OF_INTEREST_TYPE").get(null),id(STOVE_ID));Method matches=type("core.Holder").getMethod("is",type("resources.ResourceKey"));
            Predicate<Object> job=holder->{try{return (boolean)matches.invoke(holder,key);}catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot match chef stove POI",error);}};values[1]=job;values[2]=job;values[3]=signature[3].getMethod("of").invoke(null);values[4]=signature[4].getMethod("of").invoke(null);
            chef=register(professions,CHEF_ID,butcher.getClass().getConstructor(signature).newInstance(values));
        }
        ownsChef=value(chef).getClass().getMethod("name").invoke(value(chef)).toString().contains(NAME);
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot register source Chef profession/stove before world loading",error);}}
    public static synchronized void loadExisting(){try{
        var builtin=type("core.registries.BuiltInRegistries");chef=find(builtin.getField("VILLAGER_PROFESSION").get(null),CHEF_ID);stove=find(builtin.getField("POINT_OF_INTEREST_TYPE").get(null),STOVE_ID);
        if(chef==null||stove==null)throw new IllegalStateException("Chef registry bootstrap did not run");Object profession=value(chef);ownsChef=profession.getClass().getMethod("name").invoke(profession).toString().contains(NAME);
    }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot access registered Chef profession",error);}}
}
