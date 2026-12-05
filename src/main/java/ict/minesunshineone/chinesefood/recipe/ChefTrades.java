package ict.minesunshineone.chinesefood.recipe;

import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.*;
import org.bukkit.entity.Villager;
import org.bukkit.event.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.nio.file.Path;
import java.util.*;
import java.util.function.*;

/** Source listings enter the genuine Chef pool before native selection, stock and XP handling. */
public final class ChefTrades extends IdSectionConfigParser implements Listener,AutoCloseable {
    public static final Key TYPE=Key.of("kaleidoscope_chinesefood:chef_trades");
    private record Entry(Key id,String profession,int level,Key input,int inputCount,Key result,int resultCount,int maxUses,int xp,float multiplier,Object trade,Object holder,Object costStack,Object resultStack,boolean enchanted){}
    private final JavaPlugin plugin;private final ChefTradeNative access=new ChefTradeNative();private final ChefTradePreview preview=new ChefTradePreview();private final ChefTradeHooks hooks=new ChefTradeHooks();private final LoadingStage stage=new LoadingStage("chinesefood chef trades");
    private final List<Entry> pending=new ArrayList<>();private volatile List<Entry> entries=List.of();private final Map<Object,Entry> costs=Collections.synchronizedMap(new WeakHashMap<>());
    private final ChefEquipmentTrade equipment=new ChefEquipmentTrade();
    private final java.util.concurrent.atomic.AtomicBoolean previewLogged=new java.util.concurrent.atomic.AtomicBoolean();
    public final BiFunction<Object,Object,Object> poolCallback=this::pool;public final BiFunction<Object,Object[],Object> offerCallback=this::offer;public final BiFunction<Object,Object[],Boolean> costCallback=this::match;public final BiFunction<Object,Object[],Object> previewCallback=this::projectOffers;
    private final ChefCareer career=new ChefCareer();
    public final Predicate<Object> careerDeferCallback=career::defer;
    public final BiConsumer<Object,Object> careerTickCallback=career::tick;
    public boolean hasPendingCareer(){return career.hasPending();}
    public final java.util.function.BiPredicate<Object,Object> restockPriceCallback=ChefRestockPrice::resend;
    public ChefTrades(JavaPlugin plugin){this.plugin=plugin;}
    public boolean active(){return !entries.isEmpty();}
    public boolean hasCosts(){return !costs.isEmpty();}
    @Override public Key type(){return TYPE;}
    @Override public String[] sectionId(){return new String[]{TYPE.asString()};}
    @Override public LoadingStage loadingStage(){return stage;}
    @Override public List<LoadingStage> dependencies(){return List.of(LoadingStages.ITEM,LoadingStages.IMAGE);}
    @Override public int count(){return pending.size();}
    @Override public void preProcess(){pending.clear();clearIdToPath();}
    @Override protected void parseSection(Pack pack,Path path,Key id,ConfigSection section){
        if(!id.namespace().equals(TYPE.namespace()))throw new IllegalArgumentException("Chef trade must use addon namespace");String profession=section.getNonNullIdentifier("profession").asString();int level=section.getInt("level",1),inputCount=section.getInt("input-count",1),resultCount=section.getInt("result-count",1),maxUses=section.getInt("max-uses",16),xp=section.getInt("villager-xp",2);float multiplier=section.getFloat("price-multiplier",.05f);Key input=section.getNonNullIdentifier("input"),result=section.getNonNullIdentifier("result");
        if(level<1||level>5||inputCount<1||inputCount>64||resultCount<1||resultCount>64||maxUses<1||xp<0||!Float.isFinite(multiplier)||multiplier<0)throw new IllegalArgumentException("Invalid chef trade counts/price");Item cost=Item.byId(input),output=Item.byId(result);if(cost==null||cost.isEmpty()||output==null||output.isEmpty())return;
        output=output.copyWithCount(resultCount);var book=section.getSection("source-recipe");
        if(book!=null){
            var kitchen=Bukkit.getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");if(kitchen==null||!kitchen.isEnabled())return;
            var appliance=net.kaleidoscope.cookery.recipe.ApplianceType.valueOf(book.getNonNullString("appliance").toUpperCase(Locale.ROOT));Key dish=book.getNonNullIdentifier("result");List<Key> ingredients=book.getStringList("ingredients").stream().map(Key::of).toList();
            Item dishItem=Item.byId(dish);if(dishItem==null||dishItem.isEmpty()||ingredients.stream().anyMatch(key->{Item value=Item.byId(key);return value==null||value.isEmpty();}))return;
            var stack=ItemStackUtils.getBukkitStack(output);net.kaleidoscope.cookery.util.RecipeUtils.setSourceRecipeItem(stack,appliance,dish,ingredients);output=ItemStackUtils.wrap(stack);
        }
        boolean enchanted=section.getBoolean("source-enchanted-equipment",false);if(enchanted&&(!input.equals(Key.of("minecraft:emerald"))||resultCount!=1))throw new IllegalArgumentException("Enchanted Chef trade requires emeralds and one result");
        var built=access.trade(cost.copyWithCount(inputCount),output,maxUses,xp,multiplier);pending.add(new Entry(id,profession,level,input,inputCount,result,resultCount,maxUses,xp,multiplier,built.trade(),access.reference(built.trade()),built.costStack(),built.resultStack(),enchanted));
    }
    @Override public void postProcess(){entries=List.copyOf(pending);}
    private boolean profession(Entry entry,Villager villager){String actual=villager.getProfession().getKey().toString();return actual.equals(entry.profession)||actual.equals(entry.profession.replace("kaleidoscope_cookery:","kaleidoscopecookery:"));}
    private Object pool(Object raw,Object original){if(!(EntityProxy.INSTANCE.getBukkitEntity(raw) instanceof Villager villager)||!Bukkit.isOwnedByCurrentRegion(villager))return original;List<Object> holders=null;
        if(ict.minesunshineone.chinesefood.bootstrap.ChefRegistry.ownsChef&&villager.getProfession().getKey().toString().equals(ict.minesunshineone.chinesefood.bootstrap.ChefRegistry.CHEF_ID))holders=new ArrayList<>();
        for(Entry entry:entries)if(villager.getVillagerLevel()==entry.level&&profession(entry,villager)){if(holders==null)holders=new ArrayList<>(access.holders(original));if(!holders.contains(entry.holder))holders.add(entry.holder);}
        return holders==null?original:access.set(holders);
    }
    private Object offer(Object trade,Object[] arguments){Object offer=arguments[0];for(Entry entry:entries)if(entry.trade==trade){if(entry.enchanted)return equipment.create(arguments[1],entry.resultStack,entry.inputCount,entry.maxUses,entry.xp,entry.multiplier);costs.put(offer,entry);break;}return offer;}
    private Boolean match(Object offer,Object[] offered){Entry source=costs.get(offer);Item first=ItemStackUtils.wrap(ItemStackUtils.asCraftMirror(offered[0]));if(source==null)for(Entry entry:entries)if(first.id().equals(entry.input)&&profile(offer,entry)){source=entry;costs.put(offer,entry);break;}if(source==null||!profile(offer,source))return null;Item second=ItemStackUtils.wrap(ItemStackUtils.asCraftMirror(offered[1]));return first.id().equals(source.input)&&first.count()>=access.costCount(offer)&&second.isEmpty();}
    private Object projectOffers(Object player,Object[] send){
        var snapshot=entries;
        try{return preview.project(player,(int)send[0],send[1],(chef,offer)->{
            Entry own=costs.get(offer);
            if(own!=null&&(!profession(own,chef)||!profile(offer,own)))return null;
            if(own==null)for(Entry e:snapshot)if(profession(e,chef)&&profile(offer,e)){own=e;break;}
            if(own==null||own.input.namespace().equals("minecraft"))return null;
            return Item.byId(own.input);
        });}catch(RuntimeException failure){
            if(previewLogged.compareAndSet(false,true))plugin.getLogger().log(java.util.logging.Level.WARNING,"Chef preview unchanged after an unsupported packet projection",failure);
            return send[1];
        }
    }
    private boolean profile(Object offer,Entry entry){return access.profile(offer,entry.costStack,entry.resultStack,entry.maxUses,entry.xp,entry.multiplier);}
    @EventHandler public void reload(CraftEngineReloadEvent event){if(!active())return;var registry=Bukkit.getRegistry(Villager.Profession.class);long providers=registry==null?0:registry.stream().filter(value->entries.stream().anyMatch(entry->value.getKey().toString().equals(entry.profession)||value.getKey().toString().equals(entry.profession.replace("kaleidoscope_cookery:","kaleidoscopecookery:")))).count();plugin.getLogger().info("Chef trade definitions="+entries.size()+" native profession providers="+providers+(providers==0?"; inactive until Kitchen supplies the chef profession":""));}
    @Override public void close(){entries=List.of();costs.clear();career.clear();HandlerList.unregisterAll(this);hooks.close();}
}
