package ict.minesunshineone.chinesefood.plugin;

import ict.minesunshineone.addons.plugin.BinaryAddonPlugin;
import ict.minesunshineone.chinesefood.effect.LavaSwimEffects;
import ict.minesunshineone.chinesefood.effect.LavaSwimHooks;
import ict.minesunshineone.chinesefood.block.BambooBenchShape;
import ict.minesunshineone.chinesefood.block.behavior.BambooBenchBehavior;
import ict.minesunshineone.chinesefood.block.BambooTableShape;
import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.block.BambooTableListener;
import ict.minesunshineone.chinesefood.block.CornStringShape;
import ict.minesunshineone.chinesefood.block.behavior.BambooTableBehavior;
import ict.minesunshineone.chinesefood.item.BambooTableItemBehavior;
import ict.minesunshineone.chinesefood.recipe.PickleJarRecipes;
import ict.minesunshineone.chinesefood.block.behavior.PickleJarBehavior;
import ict.minesunshineone.chinesefood.block.PickleJarListener;
import ict.minesunshineone.chinesefood.block.PickleJarShape;
import ict.minesunshineone.chinesefood.block.FreezerListener;
import ict.minesunshineone.chinesefood.block.behavior.FreezerBehavior;
import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import ict.minesunshineone.chinesefood.item.FreezerItemBehavior;
import ict.minesunshineone.chinesefood.recipe.FreezerRecipes;
import ict.minesunshineone.chinesefood.block.BowlContainers;
import ict.minesunshineone.chinesefood.block.BowlStackListener;
import ict.minesunshineone.chinesefood.block.BowlStackShape;
import ict.minesunshineone.chinesefood.block.behavior.BowlStackBehavior;
import ict.minesunshineone.chinesefood.item.MooncakeMold;
import ict.minesunshineone.chinesefood.item.MoldFinishHook;
import ict.minesunshineone.chinesefood.item.MooncakeItemBehavior;
import ict.minesunshineone.chinesefood.item.MooncakeFood;
import ict.minesunshineone.chinesefood.block.behavior.MooncakeBehavior;
import ict.minesunshineone.chinesefood.block.MooncakeShape;
import net.momirealms.craftengine.core.block.behavior.BlockBehaviors;
import net.momirealms.craftengine.core.util.Key;

public final class KaleidoscopeChineseFoodPlugin extends BinaryAddonPlugin implements java.util.function.Function<String, Object> {
    @Override public Object apply(String name) {
        if("ictChefAppearance".equals(name))return isEnabled()&&chefAppearance!=null?chefAppearance.changed:null;
        if("ictChefAppearancePairing".equals(name))return isEnabled()&&chefAppearance!=null?chefAppearance.pairing:null;
        if("ictChefMetadata".equals(name))return chefMetadata==null?null:chefMetadata.callback;
        if("ictChefPoiType".equals(name))return isEnabled()&&chefWorkplaces!=null?chefWorkplaces.typeCallback:null;
        if("ictChefPoiHas".equals(name))return isEnabled()&&chefWorkplaces!=null?chefWorkplaces.hasCallback:null;
        if("ictChefPoiMatches".equals(name))return isEnabled()&&chefWorkplaces!=null?chefWorkplaces.matchCallback:null;
        if("ictChefPoiStates".equals(name))return isEnabled()&&chefWorkplaces!=null?chefWorkplaces.statesCallback:null;
        if("ictChefPool".equals(name))return isEnabled()&&chefTrades!=null&&(chefTrades.active()||ict.minesunshineone.chinesefood.bootstrap.ChefRegistry.ownsChef)?chefTrades.poolCallback:null;
        if("ictChefOffer".equals(name))return isEnabled()&&chefTrades!=null&&chefTrades.active()?chefTrades.offerCallback:null;
        if("ictChefCareerDefer".equals(name))return isEnabled()&&chefTrades!=null&&chefTrades.active()?chefTrades.careerDeferCallback:null;
        if("ictChefCareerTick".equals(name))return isEnabled()&&chefTrades!=null&&chefTrades.hasPendingCareer()?chefTrades.careerTickCallback:null;
        if("ictChefRestockPrice".equals(name))return isEnabled()&&chefTrades!=null&&chefTrades.active()?chefTrades.restockPriceCallback:null;
        if("ictChefPreview".equals(name))return isEnabled()&&chefTrades!=null&&chefTrades.active()?chefTrades.previewCallback:null;
        if("ictChefCost".equals(name))return isEnabled()&&chefTrades!=null&&(chefTrades.active()||chefTrades.hasCosts())?chefTrades.costCallback:null;
        if("ictCroakerSpawnMembership".equals(name))return isEnabled()&&croakerSpawns!=null&&croakerSpawns.active()?croakerSpawns.membershipCallback:null;
        if("ictCroakerSpawnPool".equals(name))return isEnabled()&&croakerSpawns!=null&&croakerSpawns.active()?croakerSpawns.poolCallback:null;
        if("ictCroakerSpawnScope".equals(name))return isEnabled()&&croakerSpawns!=null&&croakerSpawns.active()?croakerSpawns.scopeCallback:null;
        if("ictCroakerSpawnSelect".equals(name))return isEnabled()&&croakerSpawns!=null&&croakerSpawns.active()?croakerSpawns.selectCallback:null;
        if("ictCroakerSpawnCreate".equals(name))return isEnabled()&&croakerSpawns!=null&&croakerSpawns.active()?croakerSpawns.createCallback:null;
        if("ictCroakerPick".equals(name))return isEnabled()&&croakerGameplay!=null&&croakerGameplay.active()?croakerGameplay.pickCallback:null;
        if("ictCroakerSchoolScope".equals(name))return isEnabled()&&croakerGameplay!=null&&croakerGameplay.active()?croakerGameplay.schoolScopeCallback:null;
        if("ictCroakerSchoolCandidate".equals(name))return isEnabled()&&croakerGameplay!=null&&croakerGameplay.filtering()?croakerGameplay.schoolCandidateCallback:null;
        if("ictCroakerSchoolLeader".equals(name))return isEnabled()&&croakerGameplay!=null&&croakerGameplay.active()?croakerGameplay.schoolLeaderCallback:null;
        if("ictCroakerTick".equals(name))return isEnabled()&&croakers!=null&&croakers.available()?croakers.tickCallback:null;
        if("ictCroakerMetadata".equals(name))return isEnabled()&&croakers!=null&&croakers.hasStates()?croakers.metadataCallback:null;
        if("ictLanternDispense".equals(name))return isEnabled()?lanternDispense:null;
        if("ictFirecrackerHit".equals(name))return isEnabled()?firecrackerImpact:null;
        if("ictFirecrackerSkipEntityHit".equals(name))return isEnabled()?firecrackerHit:null;
        if("ictStrawBedStart".equals(name))return isEnabled()?bedStart:null;
        if("ictStrawBedPosition".equals(name))return isEnabled()&&bedSleep!=null&&bedSleep.hasOrientation()?bedPosition:null;
        if("ictStrawBedValid".equals(name))return isEnabled()&&bedSleep!=null&&bedSleep.hasOrientation()?bedValid:null;
        if("ictStrawBedFacing".equals(name))return isEnabled()&&bedSleep!=null&&bedSleep.hasOrientation()?bedFacing:null;
        if("ictStrawBedTick".equals(name))return isEnabled()&&bedSleep!=null&&bedSleep.hasSleepers()?bedTick:null;
        if("ictMooncakeMoldFinish".equals(name))return ictMooncakeMoldFinish();
        return "ictLavaSwim".equals(name)?ictLavaSwim():nativeCallback(name);
    }
    private ict.minesunshineone.chinesefood.block.StrawBedSleep bedSleep;
    private ict.minesunshineone.chinesefood.entity.CroakerProjection croakers;
    private ict.minesunshineone.chinesefood.entity.CroakerGameplay croakerGameplay;
    private ict.minesunshineone.chinesefood.entity.CroakerSpawns croakerSpawns;
    private ict.minesunshineone.chinesefood.block.StrawBedHooks bedHooks;
    private ict.minesunshineone.addons.block.StateBlockShape bedShape;
    private ict.minesunshineone.addons.block.StateBlockShape bannerShape;
    private ict.minesunshineone.addons.block.StateBlockShape coupletShape;
    private ict.minesunshineone.chinesefood.recipe.RiceBowlNativeRecipes riceBowlNative;
    private ict.minesunshineone.addons.block.StateBlockShape firecrackerShape;
    private ict.minesunshineone.addons.block.StateBlockShape lanternShape;
    private ict.minesunshineone.chinesefood.entity.KongmingLanterns lanterns;
    private ict.minesunshineone.chinesefood.entity.LanternDispenserHooks lanternHooks;
    private java.util.function.BiFunction<Object,Object,Object> lanternDispense;
    private ict.minesunshineone.chinesefood.item.FirecrackerHooks firecrackerHooks;
    private java.util.function.Predicate<Object> firecrackerHit;
    private java.util.function.BiPredicate<Object,Object> firecrackerImpact;
    private java.util.function.BiFunction<Object,Object,Boolean> bedStart;
    private java.util.function.BiFunction<Object,Object,Boolean> bedPosition;
    private java.util.function.Function<Object,Boolean> bedValid;
    private java.util.function.Function<Object,Object> bedFacing;
    private java.util.function.Consumer<Object> bedTick;
    private LavaSwimEffects effects;
    private LavaSwimHooks lavaHooks;
    private BambooBenchShape benchShape;
    private BambooTableShape tableShape;
    private CornStringShape cornShape;
    private ict.minesunshineone.chinesefood.block.FuUpdates fuUpdates;
    private ict.minesunshineone.addons.block.StateBlockShape fuShape;
    private java.util.function.BiFunction<Object, String, Object> lavaCallback;
    @Override public LavaSwimEffects effects() { return effects; }
    public java.util.function.BiFunction<Object, String, Object> ictLavaSwim() { return isEnabled() && effects != null && effects.needed() ? lavaCallback : null; }
    private PickleJarRecipes pickles;
    private PickleJarShape shape;
    private FreezerRecipes freezers;
    private ict.minesunshineone.chinesefood.recipe.ConditionalCraftingRecipes conditionalCrafting;
    private ict.minesunshineone.chinesefood.recipe.ChefTrades chefTrades;
    private ict.minesunshineone.chinesefood.entity.ChefMetadata chefMetadata;
    private ict.minesunshineone.chinesefood.entity.ChefAppearance chefAppearance;
    private ict.minesunshineone.chinesefood.compat.ChefWorkplaces chefWorkplaces;
    private BowlContainers bowlContainers;
    private BowlStackShape bowlShape;
    private MoldFinishHook moldHook;
    private ict.minesunshineone.chinesefood.event.MidAutumnGift midAutumn;
    private MooncakeShape mooncakeShape;
    private MooncakeFood mooncakeFood;
    private ict.minesunshineone.addons.block.StateBlockShape eggplantShape,saltShape,bambooEggShape;
    private ict.minesunshineone.addons.block.StateBlockShape goldenPlateShape,enchantedPlateShape;
    private java.util.function.BiFunction<org.bukkit.entity.LivingEntity, org.bukkit.inventory.ItemStack, Boolean> moldFinish;
    public java.util.function.BiFunction<org.bukkit.entity.LivingEntity, org.bukkit.inventory.ItemStack, Boolean> ictMooncakeMoldFinish() { return isEnabled() ? moldFinish : null; }
    public BowlContainers bowlContainers() { return bowlContainers; }
    private final java.util.Set<FreezerController> loadedFreezers = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public FreezerRecipes freezers() { return freezers; }
    public void track(FreezerController controller, boolean loaded) { if (loaded) loadedFreezers.add(controller); else loadedFreezers.remove(controller); }
    public PickleJarRecipes pickles() { return pickles; }
    public String namespace() { return "kaleidoscope_chinesefood"; }
    public String command() { return "kcf"; }
    @Override protected void onConsumed(org.bukkit.entity.LivingEntity actor, org.bukkit.inventory.ItemStack food) {
        if (mooncakeFood != null) mooncakeFood.consumed(actor, food);
    }
    @Override public void onEnable() {
        chefMetadata=new ict.minesunshineone.chinesefood.entity.ChefMetadata();
        super.onEnable();
        chefWorkplaces=new ict.minesunshineone.chinesefood.compat.ChefWorkplaces(this);getServer().getPluginManager().registerEvents(chefWorkplaces,this);
        getServer().getPluginManager().registerEvents(new ict.minesunshineone.chinesefood.recipe.SourceRecipeUnlocks(this),this);
        getServer().getPluginManager().registerEvents(new ict.minesunshineone.chinesefood.entity.YellowCroakers(),this);
        croakerGameplay=new ict.minesunshineone.chinesefood.entity.CroakerGameplay(this);
        croakerSpawns=new ict.minesunshineone.chinesefood.entity.CroakerSpawns(this);
        croakers=new ict.minesunshineone.chinesefood.entity.CroakerProjection(this);
        var riceBowlId=ict.minesunshineone.chinesefood.recipe.RiceBowlRecipe.ID;
        if(net.momirealms.craftengine.core.registry.BuiltInRegistries.RECIPE_SERIALIZER.getValue(riceBowlId)==null)net.momirealms.craftengine.core.item.recipe.RecipeSerializers.register(riceBowlId,new ict.minesunshineone.chinesefood.recipe.RiceBowlRecipe.Serializer());
        riceBowlNative=new ict.minesunshineone.chinesefood.recipe.RiceBowlNativeRecipes(this);getServer().getPluginManager().registerEvents(riceBowlNative,this);
        var coupletId=Key.of(ict.minesunshineone.chinesefood.block.CoupletGroups.ID);
        BlockBehaviors.register(coupletId,(block,section)->new ict.minesunshineone.chinesefood.block.behavior.CoupletBehavior(block,this,fuUpdates));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(coupletId,(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.CoupletItemBehavior(this::isEnabled));
        coupletShape=new ict.minesunshineone.addons.block.StateBlockShape(coupletId.asString(),state->{var facing=state.get(state.<net.momirealms.craftengine.core.util.Direction>getProperty("facing"));return switch(facing){case NORTH->new double[][]{{4,0,15.9,12,16,16}};case SOUTH->new double[][]{{4,0,0,12,16,.1}};case EAST->new double[][]{{0,0,4,.1,16,12}};case WEST->new double[][]{{15.9,0,4,16,16,12}};default->throw new IllegalStateException("Couplet facing");};},false);
        getServer().getPluginManager().registerEvents(coupletShape,this);coupletShape.bind();getServer().getPluginManager().registerEvents(new ict.minesunshineone.chinesefood.block.CoupletListener(),this);
        lanterns=new ict.minesunshineone.chinesefood.entity.KongmingLanterns(this);lanternDispense=lanterns::dispense;lanternHooks=new ict.minesunshineone.chinesefood.entity.LanternDispenserHooks();
        getServer().getPluginManager().registerEvents(lanterns,this);
        var lanternId=Key.of(ict.minesunshineone.chinesefood.entity.KongmingLanterns.ID);
        BlockBehaviors.register(lanternId,(block,section)->new ict.minesunshineone.chinesefood.block.behavior.KongmingLanternBehavior(block,this,lanterns));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(lanternId,(pack,path,id,section)->new ict.minesunshineone.addons.item.GuardedBlockItemBehavior(lanternId,lanternId));
        lanternShape=new ict.minesunshineone.addons.block.StateBlockShape(lanternId.asString(),state->new double[][]{{2,0,2,14,16,14}},true);getServer().getPluginManager().registerEvents(lanternShape,this);lanternShape.bind();
        var firecrackers=new ict.minesunshineone.chinesefood.item.FirecrackerProjectiles(this);
        firecrackerHit=firecrackers::skipNativeHit;firecrackerImpact=firecrackers::hit;firecrackerHooks=new ict.minesunshineone.chinesefood.item.FirecrackerHooks();
        var firecrackerId=Key.of(ict.minesunshineone.chinesefood.block.FirecrackerEffects.ID);
        BlockBehaviors.register(firecrackerId,(block,section)->new ict.minesunshineone.chinesefood.block.behavior.FirecrackerBehavior(block,this));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(firecrackerId,(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.FirecrackerItemBehavior(firecrackers));
        firecrackerShape=new ict.minesunshineone.addons.block.StateBlockShape(firecrackerId.asString(),state->new double[][]{{6,0,6,10,8,10}},true);
        getServer().getPluginManager().registerEvents(firecrackerShape,this);firecrackerShape.bind();
        BlockBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.BannerGroups.ID),(block,section)->new ict.minesunshineone.chinesefood.block.behavior.BannerBehavior(block,this,fuUpdates));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.BannerGroups.ID),(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.BannerItemBehavior(this::isEnabled));
        bannerShape=new ict.minesunshineone.addons.block.StateBlockShape(ict.minesunshineone.chinesefood.block.BannerGroups.ID,state->{var facing=state.get(state.<net.momirealms.craftengine.core.util.Direction>getProperty("facing"));return switch(facing){case NORTH->new double[][]{{0,2,15.9,16,10,16}};case SOUTH->new double[][]{{0,2,0,16,10,.1}};case EAST->new double[][]{{0,2,0,.1,10,16}};case WEST->new double[][]{{15.9,2,0,16,10,16}};default->throw new IllegalStateException("Banner facing");};},false);
        getServer().getPluginManager().registerEvents(bannerShape,this);bannerShape.bind();getServer().getPluginManager().registerEvents(new ict.minesunshineone.chinesefood.block.BannerListener(),this);
        bedSleep=new ict.minesunshineone.chinesefood.block.StrawBedSleep(this);bedStart=bedSleep::start;bedPosition=bedSleep::position;bedValid=bedSleep::valid;bedFacing=bedSleep::orientation;bedTick=bedSleep::tick;
        BlockBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.StrawBedStructure.ID),(block,section)->new ict.minesunshineone.chinesefood.block.behavior.StrawBedBehavior(block,bedSleep));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.StrawBedStructure.ID),(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.StrawBedItemBehavior(this::isEnabled));
        getServer().getPluginManager().registerEvents(bedSleep,this);bedHooks=new ict.minesunshineone.chinesefood.block.StrawBedHooks();
        bedShape=new ict.minesunshineone.addons.block.StateBlockShape(ict.minesunshineone.chinesefood.block.StrawBedStructure.ID,ict.minesunshineone.chinesefood.block.StrawBedStructure::boxes,true);getServer().getPluginManager().registerEvents(bedShape,this);bedShape.bind();
        bowlContainers = new BowlContainers();
        for(String plate:java.util.List.of(ict.minesunshineone.chinesefood.block.behavior.ApplePlatterBehavior.GOLDEN,ict.minesunshineone.chinesefood.block.behavior.ApplePlatterBehavior.ENCHANTED)) {
            BlockBehaviors.register(Key.of(plate),(block,section)->new ict.minesunshineone.chinesefood.block.behavior.ApplePlatterBehavior(block,plate.equals(ict.minesunshineone.chinesefood.block.behavior.ApplePlatterBehavior.ENCHANTED)));
            net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(plate),(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.GuardedBlockItemBehavior(Key.of(plate)));
            var plateShape=new ict.minesunshineone.addons.block.StateBlockShape(plate,state->new double[][]{{4,0,4,12,2,12},{6,2,6,10,4,10},{1,4,1,15,6,15}},true);
            if(plate.equals(ict.minesunshineone.chinesefood.block.behavior.ApplePlatterBehavior.GOLDEN))goldenPlateShape=plateShape;else enchantedPlateShape=plateShape;
            getServer().getPluginManager().registerEvents(plateShape,this);plateShape.bind();
        }
        var bambooEgg=ict.minesunshineone.chinesefood.block.behavior.BambooEggBehavior.ID;
        BlockBehaviors.register(Key.of(bambooEgg),(block,section)->new ict.minesunshineone.chinesefood.block.behavior.BambooEggBehavior(block));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(bambooEgg),(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.GuardedBlockItemBehavior(Key.of(bambooEgg)));
        bambooEggShape=new ict.minesunshineone.addons.block.StateBlockShape(bambooEgg,state->ict.minesunshineone.chinesefood.block.BambooEggRules.boxes(state.get(state.<Integer>getProperty("count")),state.get(state.<net.momirealms.craftengine.core.util.Direction>getProperty("facing"))),true);
        getServer().getPluginManager().registerEvents(bambooEggShape,this);bambooEggShape.bind();
        fuUpdates=new ict.minesunshineone.chinesefood.block.FuUpdates(this);
        BlockBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.behavior.FuBehavior.ID),(block,section)->new ict.minesunshineone.chinesefood.block.behavior.FuBehavior(block,fuUpdates));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.behavior.FuBehavior.ID),(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.FuItemBehavior());
        fuShape=new ict.minesunshineone.addons.block.StateBlockShape(ict.minesunshineone.chinesefood.block.behavior.FuBehavior.ID,state->ict.minesunshineone.chinesefood.block.FuRules.boxes(state.get(state.<String>getProperty("fu_state")),state.get(state.<net.momirealms.craftengine.core.util.Direction>getProperty("facing"))),false);
        getServer().getPluginManager().registerEvents(fuUpdates,this);getServer().getPluginManager().registerEvents(fuShape,this);fuShape.bind();
        getServer().getPluginManager().registerEvents(new ict.minesunshineone.chinesefood.block.WallDecorationBucket(this),this);
        BlockBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.behavior.EggplantBehavior.ID),ict.minesunshineone.chinesefood.block.behavior.EggplantBehavior::new);
        BlockBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.behavior.SaltBehavior.ID),(block,section)->new ict.minesunshineone.chinesefood.block.behavior.SaltBehavior(block));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(ict.minesunshineone.chinesefood.block.behavior.SaltBehavior.ITEM),(pack,path,id,section)->new ict.minesunshineone.chinesefood.item.SaltItemBehavior());
        eggplantShape=new ict.minesunshineone.addons.block.StateBlockShape(ict.minesunshineone.chinesefood.block.behavior.EggplantBehavior.ID,
                state->new double[][]{{0,0,0,16,state.get(state.<Integer>getProperty("age"))+2,16}},false);
        saltShape=new ict.minesunshineone.addons.block.StateBlockShape(ict.minesunshineone.chinesefood.block.behavior.SaltBehavior.ID,
                state->ict.minesunshineone.chinesefood.block.SaltRules.boxes(state.get(state.<Integer>getProperty("stack_count")),state.get(state.<net.momirealms.craftengine.core.util.Direction>getProperty("facing")).name().toLowerCase(java.util.Locale.ROOT)),true);
        getServer().getPluginManager().registerEvents(eggplantShape,this);eggplantShape.bind();
        getServer().getPluginManager().registerEvents(saltShape,this);saltShape.bind();
        var kitchen=getServer().getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
        if(kitchen!=null&&kitchen.isEnabled())getServer().getPluginManager().registerEvents(new ict.minesunshineone.chinesefood.block.EggplantSickleListener(),this);
        var optionalRecipe = ict.minesunshineone.chinesefood.recipe.OptionalShapelessSerializer.ID;
        conditionalCrafting=new ict.minesunshineone.chinesefood.recipe.ConditionalCraftingRecipes();registerParser(conditionalCrafting);getServer().getPluginManager().registerEvents(conditionalCrafting,this);
        chefAppearance = new ict.minesunshineone.chinesefood.entity.ChefAppearance();
        chefTrades=new ict.minesunshineone.chinesefood.recipe.ChefTrades(this);registerParser(chefTrades);getServer().getPluginManager().registerEvents(chefTrades,this);
        if (net.momirealms.craftengine.core.registry.BuiltInRegistries.RECIPE_SERIALIZER.getValue(optionalRecipe) == null)
            net.momirealms.craftengine.core.item.recipe.RecipeSerializers.register(optionalRecipe, new ict.minesunshineone.chinesefood.recipe.OptionalShapelessSerializer());
        effects = new LavaSwimEffects(this); lavaCallback = effects::nativeOverride;
        lavaHooks = new LavaSwimHooks(); effects.start();
        midAutumn=new ict.minesunshineone.chinesefood.event.MidAutumnGift(this);getServer().getPluginManager().registerEvents(midAutumn,this);midAutumn.start();
        var mold = new MooncakeMold(); moldFinish = mold::finish; moldHook = new MoldFinishHook();
        shape = new PickleJarShape(); bowlShape = new BowlStackShape(); mooncakeShape = new MooncakeShape();
        pickles = new PickleJarRecipes(this); registerParser(pickles);
        BlockBehaviors.register(Key.of("kaleidoscope_chinesefood:pickle_jar"), (block, section) -> new PickleJarBehavior(block, this));
        getServer().getPluginManager().registerEvents(new PickleJarListener(), this);
        getServer().getPluginManager().registerEvents(shape, this); shape.bind();
        freezers = new FreezerRecipes(this);
        registerParser(freezers);
        registerRecipeGuide(()->ict.minesunshineone.chinesefood.ui.ChineseFoodRecipeGuide.entries(pickles,freezers));
        BlockBehaviors.register(Key.of("kaleidoscope_chinesefood:freezer"), (block, section) -> new FreezerBehavior(block, this));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of("kaleidoscope_chinesefood:freezer"), (pack, path, id, section) -> new FreezerItemBehavior(section.getNonNullIdentifier("block")));
        getServer().getPluginManager().registerEvents(new FreezerListener(), this);
        BlockBehaviors.register(Key.of("kaleidoscope_chinesefood:bowl_stack"), (block, section) -> new BowlStackBehavior(block, this));
        getServer().getPluginManager().registerEvents(new BowlStackListener(), this);
        getServer().getPluginManager().registerEvents(bowlShape, this); bowlShape.bind();
        getServer().getPluginManager().registerEvents(mold, this);
        BlockBehaviors.register(Key.of(MooncakeBehavior.BLOCK), (block, section) -> new MooncakeBehavior(block));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(MooncakeBehavior.ITEM), (pack, path, id, section) -> new MooncakeItemBehavior());
        getServer().getPluginManager().registerEvents(mooncakeShape, this); mooncakeShape.bind();
        mooncakeFood = new MooncakeFood(this);getServer().getPluginManager().registerEvents(mooncakeFood,this);
        benchShape = new BambooBenchShape();
        BlockBehaviors.register(Key.of(BambooBenchBehavior.ID), (block, section) -> new BambooBenchBehavior(block));
        getServer().getPluginManager().registerEvents(benchShape, this); benchShape.bind();
        tableShape = new BambooTableShape();
        BlockBehaviors.register(Key.of(BambooTableStructure.ID), (block, section) -> new BambooTableBehavior(block, this));
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(Key.of(BambooTableStructure.ID), (pack, path, id, section) -> new BambooTableItemBehavior());
        getServer().getPluginManager().registerEvents(new BambooTableListener(), this);
        getServer().getPluginManager().registerEvents(tableShape, this); tableShape.bind();
        cornShape = new CornStringShape(); getServer().getPluginManager().registerEvents(cornShape, this); cornShape.bind();
    }
    @Override public void onDisable(){try{if(chefAppearance!=null)chefAppearance.close();}finally{closeChef();}}
    private void closeChef(){try{if(chefWorkplaces!=null)chefWorkplaces.close();}finally{try{if(chefTrades!=null)chefTrades.close();}finally{closeEntities();}}}
    private void closeEntities(){try{if(croakers!=null)croakers.close();}finally{try{if(croakerSpawns!=null)croakerSpawns.close();}finally{try{if(croakerGameplay!=null)croakerGameplay.close();}finally{try{if(midAutumn!=null)midAutumn.close();}finally{try{if(conditionalCrafting!=null)conditionalCrafting.close();}finally{closeLanterns();}}}}}}
    private void closeLanterns(){try{if(lanternHooks!=null)lanternHooks.close();}finally{lanternDispense=null;try{if(lanterns!=null)lanterns.close();}finally{try{if(lanternShape!=null)lanternShape.close();}finally{closeFirecrackers();}}}}
    private void closeFirecrackers(){try{if(firecrackerHooks!=null)firecrackerHooks.close();}finally{firecrackerHit=null;firecrackerImpact=null;closeBeds();}}
    private void closeBeds() {try{if(bedHooks!=null)bedHooks.close();}finally{bedStart=null;bedPosition=null;bedValid=null;bedFacing=null;bedTick=null;try{if(bedSleep!=null)bedSleep.close();}finally{try{if(bedShape!=null)bedShape.close();}finally{closeContent();}}}}
    private void closeContent(){try{if(riceBowlNative!=null)riceBowlNative.close();}finally{try{if(coupletShape!=null)coupletShape.close();}finally{closeDecorations();}}}
    private void closeDecorations() {try{if(firecrackerShape!=null)firecrackerShape.close();}finally{try{if(bannerShape!=null)bannerShape.close();}finally{ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay.close(this);closeAppliances();}}}
    private void closeAppliances() {
        try { loadedFreezers.forEach(FreezerController::closeViews); }
        finally {
            loadedFreezers.clear();
            try { if (moldHook != null) moldHook.close(); }
            finally {
                moldFinish = null;
                try { if (mooncakeShape != null) mooncakeShape.close(); }
                finally {
                    try { if (bowlShape != null) bowlShape.close(); }
                    finally { try { if (shape != null) shape.close(); } finally {
                        try { if (benchShape != null) benchShape.close(); } finally {
                            try { if (tableShape != null) tableShape.close(); } finally {
                                try { if (cornShape != null) cornShape.close(); } finally {
                                    closeEffects();
                                }
                            }
                        }
                    } }
                }
            }
        }
    }
    private void closeEffects() {
        try { if(goldenPlateShape!=null)goldenPlateShape.close(); } finally { try { if(enchantedPlateShape!=null)enchantedPlateShape.close(); } finally { try { if(bambooEggShape!=null)bambooEggShape.close(); } finally { try { if(fuUpdates!=null)fuUpdates.close(); } finally { try { if(fuShape!=null)fuShape.close(); } finally { try { if(saltShape!=null)saltShape.close(); } finally {
            try { if(eggplantShape!=null)eggplantShape.close(); } finally {
                try { if (lavaHooks != null) lavaHooks.close(); } finally { lavaCallback = null; super.onDisable(); }
            }
        } } } } } }
    }
}
