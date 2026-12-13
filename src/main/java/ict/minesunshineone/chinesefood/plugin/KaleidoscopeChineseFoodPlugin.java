package ict.minesunshineone.chinesefood.plugin;

import ict.minesunshineone.chinesefood.block.BambooBenchShape;
import ict.minesunshineone.chinesefood.block.BambooEggRules;
import ict.minesunshineone.chinesefood.block.BambooTableShape;
import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.block.BannerGroups;
import ict.minesunshineone.chinesefood.block.BannerListener;
import ict.minesunshineone.chinesefood.block.BowlContainers;
import ict.minesunshineone.chinesefood.block.BowlStackListener;
import ict.minesunshineone.chinesefood.block.BowlStackShape;
import ict.minesunshineone.chinesefood.block.ChineseFoodBlockHud;
import ict.minesunshineone.chinesefood.block.CornStringShape;
import ict.minesunshineone.chinesefood.block.CoupletGroups;
import ict.minesunshineone.chinesefood.block.CoupletListener;
import ict.minesunshineone.chinesefood.block.EggplantSickleListener;
import ict.minesunshineone.chinesefood.block.FirecrackerEffects;
import ict.minesunshineone.chinesefood.block.FreezerListener;
import ict.minesunshineone.chinesefood.block.FuRules;
import ict.minesunshineone.chinesefood.block.FuUpdates;
import ict.minesunshineone.chinesefood.block.MooncakeShape;
import ict.minesunshineone.chinesefood.block.PickleJarListener;
import ict.minesunshineone.chinesefood.block.PickleJarShape;
import ict.minesunshineone.chinesefood.block.SaltRules;
import ict.minesunshineone.chinesefood.block.StrawBedSleep;
import ict.minesunshineone.chinesefood.block.StrawBedStructure;
import ict.minesunshineone.chinesefood.block.WallDecorationBucket;
import ict.minesunshineone.chinesefood.block.behavior.ApplePlatterBehavior;
import ict.minesunshineone.chinesefood.block.behavior.BambooBenchBehavior;
import ict.minesunshineone.chinesefood.block.behavior.BambooEggBehavior;
import ict.minesunshineone.chinesefood.block.behavior.BambooTableBehavior;
import ict.minesunshineone.chinesefood.block.behavior.BannerBehavior;
import ict.minesunshineone.chinesefood.block.behavior.BowlStackBehavior;
import ict.minesunshineone.chinesefood.block.behavior.CoupletBehavior;
import ict.minesunshineone.chinesefood.block.behavior.EggplantBehavior;
import ict.minesunshineone.chinesefood.block.behavior.FirecrackerBehavior;
import ict.minesunshineone.chinesefood.block.behavior.FreezerBehavior;
import ict.minesunshineone.chinesefood.block.behavior.FuBehavior;
import ict.minesunshineone.chinesefood.block.behavior.KongmingLanternBehavior;
import ict.minesunshineone.chinesefood.block.behavior.MooncakeBehavior;
import ict.minesunshineone.chinesefood.block.behavior.PickleJarBehavior;
import ict.minesunshineone.chinesefood.block.behavior.SaltBehavior;
import ict.minesunshineone.chinesefood.block.behavior.StrawBedBehavior;
import ict.minesunshineone.chinesefood.block.entity.FreezerController;
import ict.minesunshineone.chinesefood.block.entity.render.BannerTextDisplay;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import ict.minesunshineone.chinesefood.effect.KitchenEffectMigration;
import ict.minesunshineone.chinesefood.effect.LavaSwimEffects;
import ict.minesunshineone.chinesefood.entity.CandiedSkewerTempt;
import ict.minesunshineone.chinesefood.entity.CroakerProjection;
import ict.minesunshineone.chinesefood.entity.KongmingLanterns;
import ict.minesunshineone.chinesefood.entity.YellowCroakers;
import ict.minesunshineone.chinesefood.event.MidAutumnGift;
import ict.minesunshineone.chinesefood.item.BambooTableItemBehavior;
import ict.minesunshineone.chinesefood.item.BannerItemBehavior;
import ict.minesunshineone.chinesefood.item.CoupletItemBehavior;
import ict.minesunshineone.chinesefood.item.FirecrackerItemBehavior;
import ict.minesunshineone.chinesefood.item.FirecrackerProjectiles;
import ict.minesunshineone.chinesefood.item.FreezerItemBehavior;
import ict.minesunshineone.chinesefood.item.FuItemBehavior;
import ict.minesunshineone.chinesefood.item.GuardedBlockItemBehavior;
import ict.minesunshineone.chinesefood.item.MooncakeFood;
import ict.minesunshineone.chinesefood.item.MooncakeItemBehavior;
import ict.minesunshineone.chinesefood.item.MooncakeMold;
import ict.minesunshineone.chinesefood.item.SaltItemBehavior;
import ict.minesunshineone.chinesefood.item.StrawBedItemBehavior;
import ict.minesunshineone.chinesefood.recipe.ChefTrades;
import ict.minesunshineone.chinesefood.recipe.ConditionalCraftingRecipes;
import ict.minesunshineone.chinesefood.recipe.FreezerRecipes;
import ict.minesunshineone.chinesefood.recipe.OptionalShapelessSerializer;
import ict.minesunshineone.chinesefood.recipe.PickleJarRecipes;
import ict.minesunshineone.chinesefood.ui.ChineseFoodRecipeGuide;
import ict.minesunshineone.cookery.ricebowl.RiceBowlNativeRecipes;
import ict.minesunshineone.cookery.ricebowl.RiceBowlRecipe;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.cookery.api.CookeryExtensionRegistry;
import net.kaleidoscope.lib.consumption.ConsumptionService;
import net.kaleidoscope.lib.effect.SourceFoodEffectProfiles;
import net.kaleidoscope.lib.hud.BlockHudService;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.plugin.InstantSmeltingPolicy;
import net.kaleidoscope.lib.plugin.LegacyMigrationRegistry;
import net.kaleidoscope.lib.recipe.RecipeHub;
import net.kaleidoscope.lib.recipe.SourceRecipeDiscovery;
import net.momirealms.craftengine.core.block.behavior.BlockBehaviors;
import net.momirealms.craftengine.core.item.behavior.ItemBehaviors;
import net.momirealms.craftengine.core.item.recipe.RecipeSerializers;
import net.momirealms.craftengine.core.registry.BuiltInRegistries;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class KaleidoscopeChineseFoodPlugin extends AddonPlugin {
    private static final Key RICE_BOWL_ID = Key.of(ChineseFoodIds.RICE_BOWL);
    private final Set<FreezerController> loadedFreezers = ConcurrentHashMap.newKeySet();

    private LavaSwimEffects effects;
    private SourceFoodEffectProfiles foodEffects;
    private PickleJarRecipes pickles;
    private FreezerRecipes freezers;
    private ChefTrades chefTrades;
    private ConditionalCraftingRecipes conditionalCrafting;
    private BowlContainers bowlContainers;
    private MooncakeFood mooncakeFood;

    @Override
    public String namespace() {
        return ChineseFoodIds.NAMESPACE;
    }

    @Override
    public String commandName() {
        return "kcf";
    }

    @Override
    public LavaSwimEffects effects() {
        return this.effects;
    }

    @Override
    protected java.util.List<String> requiredBlockPaths() {
        return java.util.List.of("four_joy_meatballs", "dianhong_tea", "freezer", "pickle_jar", "couplet");
    }

    @Override
    protected int requiredLibApiLevel() {
        return 3;
    }

    @Override
    protected boolean useManagedContentInstaller() {
        return true;
    }

    @Override
    protected boolean registerWorkstationSystem() {
        return false;
    }

    @Override
    protected boolean registerSourceLootSystem() {
        return true;
    }

    @Override
    protected boolean registerNativeItemUses() {
        return true;
    }

    public BowlContainers bowlContainers() {
        return this.bowlContainers;
    }

    public FreezerRecipes freezers() {
        return this.freezers;
    }

    public void track(FreezerController controller, boolean loaded) {
        if (loaded) {
            this.loadedFreezers.add(controller);
        } else {
            this.loadedFreezers.remove(controller);
        }
    }

    public PickleJarRecipes pickles() {
        return this.pickles;
    }

    @Override
    protected Set<String> additionalStations() {
        return Set.of(
                ChineseFoodRecipeGuide.STATION_PICKLE_JAR,
                ChineseFoodRecipeGuide.STATION_FREEZER,
                ChineseFoodRecipeGuide.STATION_MOONCAKE_MOLD,
                ChineseFoodRecipeGuide.STATION_SUGAR_SYRUP,
                ChineseFoodRecipeGuide.STATION_CHEF_TRADES,
                ChineseFoodRecipeGuide.STATION_SPECIAL_CRAFTING);
    }

    @Override
    protected List<String> additionalRecipeDescriptions(String station) {
        return ChineseFoodRecipeGuide.textDescriptions(
                station, this.pickles, this.freezers, this.chefTrades, this.conditionalCrafting);
    }

    @Override
    protected void additionalStatus(CommandSender sender) {
        if (this.foodEffects != null) {
            Set<String> unresolved = this.foodEffects.unresolved();
            if (!unresolved.isEmpty()) {
                sender.sendMessage("尚无效果提供者：" + String.join(", ", unresolved));
            }
        }
    }

    private void onFoodConsumed(LivingEntity actor, ItemStack food) {
        if (this.foodEffects != null) {
            this.foodEffects.apply(actor, food);
        }
        if (this.mooncakeFood != null) {
            this.mooncakeFood.consumed(actor, food);
        }
    }

    private void onFoodAfterConsumed(LivingEntity actor, ItemStack food) {
        if (this.foodEffects != null) {
            this.foodEffects.finish(actor, food);
        }
    }

    @Override
    public void onEnable() {
        CompatBridge compat = CompatBridge.get();
        manage(compat.createChefMetadata());
        super.onEnable();
        if (!isEnabled()) return;

        InstantSmeltingPolicy.instance().registerBlockBudgetOverride(this, this::isEnabled);
        LegacyMigrationRegistry.instance().register(this, KitchenEffectMigration.LEGACY, KitchenEffectMigration::migrate);
        CookeryExtensionRegistry.instance().registerTeapotCadencePrefix(
                this, "kaleidoscope_chinesefood:imported/kaleidoscope_chinesefood/teapot/");

        this.foodEffects = new SourceFoodEffectProfiles(
                this, SourceFoodEffectProfiles.QualityDurationPolicy.STRICT, true);
        registerManagedParser(this.foodEffects);
        registerConsumption(this::onFoodConsumed, (actor, food) -> {
            onFoodConsumed(actor, food);
            onFoodAfterConsumed(actor, food);
        });
        ConsumptionService.instance().registerAfter(this, this::onFoodAfterConsumed);

        manage(compat.createChefWorkplaces(this));
        SourceRecipeDiscovery recipeDiscovery = manage(new SourceRecipeDiscovery(
                this,
                namespace(),
                (tag, itemIds, out) -> getServer().getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin")
                        && KitchenTagBridge.collect(tag, itemIds, out)));
        getServer().getPluginManager().registerEvents(recipeDiscovery, this);
        getServer().getPluginManager().registerEvents(new YellowCroakers(), this);
        manage(compat.createCroakerGameplay(this));
        manage(compat.createCroakerSpawns(this));
        manage(new CroakerProjection(this));

        if (BuiltInRegistries.RECIPE_SERIALIZER.getValue(RICE_BOWL_ID) == null) {
            RecipeSerializers.register(RICE_BOWL_ID, new RiceBowlRecipe.Serializer(RICE_BOWL_ID));
        }
        RiceBowlNativeRecipes riceBowlNative = manage(new RiceBowlNativeRecipes(this, RICE_BOWL_ID));
        getServer().getPluginManager().registerEvents(riceBowlNative, this);

        FuUpdates fuUpdates = manage(new FuUpdates(this));
        Key coupletId = Key.of(CoupletGroups.ID);
        BlockBehaviors.register(coupletId, (block, section) -> new CoupletBehavior(block, this, fuUpdates));
        ItemBehaviors.register(coupletId, (pack, path, id, section) -> new CoupletItemBehavior(this::isEnabled));
        registerBlockShape(coupletId.asString(), state -> {
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            return switch (facing) {
                case NORTH -> new double[][] {{4, 0, 15.9, 12, 16, 16}};
                case SOUTH -> new double[][] {{4, 0, 0, 12, 16, 0.1}};
                case EAST -> new double[][] {{0, 0, 4, 0.1, 16, 12}};
                case WEST -> new double[][] {{15.9, 0, 4, 16, 16, 12}};
                default -> throw new IllegalStateException("Couplet facing");
            };
        }, false);
        getServer().getPluginManager().registerEvents(new CoupletListener(), this);

        KongmingLanterns lanterns = manage(new KongmingLanterns(this));
        manage(compat.lanterns().installDispenserHooks(this::isEnabled, lanterns::dispense));
        getServer().getPluginManager().registerEvents(lanterns, this);
        Key lanternId = Key.of(KongmingLanterns.ID);
        BlockBehaviors.register(lanternId, (block, section) -> new KongmingLanternBehavior(block, this, lanterns));
        ItemBehaviors.register(lanternId, (pack, path, id, section) ->
                new net.kaleidoscope.lib.block.GuardedBlockItemBehavior(lanternId, lanternId));
        registerBlockShape(lanternId.asString(), state -> new double[][] {{2, 0, 2, 14, 16, 14}}, true);

        FirecrackerProjectiles firecrackers = new FirecrackerProjectiles(this);
        manage(compat.firecrackers().installHooks(
                this::isEnabled, firecrackers::hit, firecrackers::skipNativeHit));
        Key firecrackerId = Key.of(FirecrackerEffects.ID);
        BlockBehaviors.register(firecrackerId, (block, section) -> new FirecrackerBehavior(block, this));
        ItemBehaviors.register(firecrackerId, (pack, path, id, section) -> new FirecrackerItemBehavior(firecrackers));
        registerBlockShape(firecrackerId.asString(), state -> new double[][] {{6, 0, 6, 10, 8, 10}}, true);

        BlockBehaviors.register(Key.of(BannerGroups.ID), (block, section) -> new BannerBehavior(block, this, fuUpdates));
        ItemBehaviors.register(Key.of(BannerGroups.ID), (pack, path, id, section) -> new BannerItemBehavior(this::isEnabled));
        registerBlockShape(BannerGroups.ID, state -> {
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            return switch (facing) {
                case NORTH -> new double[][] {{0, 2, 15.9, 16, 10, 16}};
                case SOUTH -> new double[][] {{0, 2, 0, 16, 10, 0.1}};
                case EAST -> new double[][] {{0, 2, 0, 0.1, 10, 16}};
                case WEST -> new double[][] {{15.9, 2, 0, 16, 10, 16}};
                default -> throw new IllegalStateException("Banner facing");
            };
        }, false);
        getServer().getPluginManager().registerEvents(new BannerListener(), this);

        StrawBedSleep bedSleep = manage(new StrawBedSleep(this));
        BlockBehaviors.register(Key.of(StrawBedStructure.ID), (block, section) -> new StrawBedBehavior(block, bedSleep));
        ItemBehaviors.register(Key.of(StrawBedStructure.ID), (pack, path, id, section) -> new StrawBedItemBehavior(this::isEnabled));
        getServer().getPluginManager().registerEvents(bedSleep, this);
        manage(compat.strawBed().installHooks(
                this::isEnabled,
                bedSleep::hasOrientation,
                bedSleep::hasSleepers,
                bedSleep::start,
                bedSleep::position,
                bedSleep::valid,
                bedSleep::orientation,
                bedSleep::tick));
        registerBlockShape(StrawBedStructure.ID, StrawBedStructure::boxes, true);

        this.bowlContainers = new BowlContainers();
        for (String plate : List.of(ApplePlatterBehavior.GOLDEN, ApplePlatterBehavior.ENCHANTED)) {
            BlockBehaviors.register(Key.of(plate), (block, section) ->
                    new ApplePlatterBehavior(block, plate.equals(ApplePlatterBehavior.ENCHANTED)));
            ItemBehaviors.register(Key.of(plate), (pack, path, id, section) -> new GuardedBlockItemBehavior(Key.of(plate)));
            registerBlockShape(plate,
                    state -> new double[][] {{4, 0, 4, 12, 2, 12}, {6, 2, 6, 10, 4, 10}, {1, 4, 1, 15, 6, 15}}, true);
        }

        String bambooEgg = BambooEggBehavior.ID;
        BlockBehaviors.register(Key.of(bambooEgg), (block, section) -> new BambooEggBehavior(block));
        ItemBehaviors.register(Key.of(bambooEgg), (pack, path, id, section) -> new GuardedBlockItemBehavior(Key.of(bambooEgg)));
        registerBlockShape(bambooEgg,
                state -> BambooEggRules.boxes(state.get(state.<Integer>getProperty("count")),
                        state.get(state.<Direction>getProperty("facing"))),
                true);

        BlockBehaviors.register(Key.of(FuBehavior.ID), (block, section) -> new FuBehavior(block, fuUpdates));
        ItemBehaviors.register(Key.of(FuBehavior.ID), (pack, path, id, section) -> new FuItemBehavior());
        getServer().getPluginManager().registerEvents(fuUpdates, this);
        registerBlockShape(FuBehavior.ID,
                state -> FuRules.boxes(state.get(state.<String>getProperty("fu_state")),
                        state.get(state.<Direction>getProperty("facing"))),
                false);

        getServer().getPluginManager().registerEvents(new WallDecorationBucket(this), this);
        BlockBehaviors.register(Key.of(EggplantBehavior.ID), EggplantBehavior::new);
        BlockBehaviors.register(Key.of(SaltBehavior.ID), (block, section) -> new SaltBehavior(block));
        ItemBehaviors.register(Key.of(SaltBehavior.ITEM), (pack, path, id, section) -> new SaltItemBehavior());
        registerBlockShape(EggplantBehavior.ID,
                state -> new double[][] {{0, 0, 0, 16, state.get(state.<Integer>getProperty("age")) + 2, 16}}, false);
        registerBlockShape(SaltBehavior.ID,
                state -> SaltRules.boxes(state.get(state.<Integer>getProperty("stack_count")),
                        state.get(state.<Direction>getProperty("facing")).name().toLowerCase(Locale.ROOT)),
                true);

        Plugin kitchen = getServer().getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
        if (kitchen != null && kitchen.isEnabled()) {
            getServer().getPluginManager().registerEvents(new EggplantSickleListener(), this);
        }

        Key optionalRecipe = OptionalShapelessSerializer.ID;
        this.conditionalCrafting = manage(new ConditionalCraftingRecipes());
        registerManagedParser(this.conditionalCrafting);
        getServer().getPluginManager().registerEvents(this.conditionalCrafting, this);

        manage(compat.createChefAppearance());
        this.chefTrades = manage(new ChefTrades(this));
        registerManagedParser(this.chefTrades);
        getServer().getPluginManager().registerEvents(this.chefTrades, this);
        if (BuiltInRegistries.RECIPE_SERIALIZER.getValue(optionalRecipe) == null) {
            RecipeSerializers.register(optionalRecipe, new OptionalShapelessSerializer());
        }

        this.effects = new LavaSwimEffects(this);
        manage(this.effects::close);
        manage(compat.lavaSwim().installHooks(
                () -> isEnabled() && this.effects != null && this.effects.needed(),
                this.effects::nativeOverride));
        this.effects.start();

        MidAutumnGift midAutumn = manage(new MidAutumnGift(this));
        getServer().getPluginManager().registerEvents(midAutumn, this);
        midAutumn.start();

        MooncakeMold mold = new MooncakeMold();
        ConsumptionService.instance().registerReplacement(this, 50, mold::replace);
        getServer().getPluginManager().registerEvents(mold, this);

        BowlStackShape bowlShape = manage(new BowlStackShape());

        this.pickles = new PickleJarRecipes(this);
        registerManagedParser(this.pickles);
        BlockBehaviors.register(Key.of(ChineseFoodIds.PICKLE_JAR), (block, section) -> new PickleJarBehavior(block, this));
        getServer().getPluginManager().registerEvents(new PickleJarListener(), this);
        registerFixedBlockShape(new PickleJarShape());

        this.freezers = new FreezerRecipes(this);
        registerManagedParser(this.freezers);
        registerRecipeHub(
                "中华美食",
                ChineseFoodIds.PICKLE_JAR,
                List.of("腌菜缸、冰箱、月饼模具、糖浆蘸取、厨师交易与特色合成"),
                ChineseFoodRecipeGuide.stations(this.pickles, this.freezers, this.chefTrades, this.conditionalCrafting));
        registerRecipeCommand();
        BlockBehaviors.register(Key.of(ChineseFoodIds.FREEZER), (block, section) -> new FreezerBehavior(block, this));
        ItemBehaviors.register(Key.of(ChineseFoodIds.FREEZER),
                (pack, path, id, section) -> new FreezerItemBehavior(section.getNonNullIdentifier("block")));
        getServer().getPluginManager().registerEvents(new FreezerListener(), this);

        BlockBehaviors.register(Key.of(ChineseFoodIds.BOWL_STACK), (block, section) -> new BowlStackBehavior(block, this));
        getServer().getPluginManager().registerEvents(new BowlStackListener(), this);
        getServer().getPluginManager().registerEvents(bowlShape, this);
        bowlShape.bind();
        registerShapeRestore(bowlShape::close);

        BlockBehaviors.register(Key.of(MooncakeBehavior.BLOCK), (block, section) -> new MooncakeBehavior(block));
        ItemBehaviors.register(Key.of(MooncakeBehavior.ITEM), (pack, path, id, section) -> new MooncakeItemBehavior());
        registerFixedBlockShape(new MooncakeShape());

        this.mooncakeFood = new MooncakeFood(this);
        getServer().getPluginManager().registerEvents(this.mooncakeFood, this);

        BambooBenchShape benchShape = manage(new BambooBenchShape());
        BlockBehaviors.register(Key.of(BambooBenchBehavior.ID), (block, section) -> new BambooBenchBehavior(block));
        getServer().getPluginManager().registerEvents(benchShape, this);
        benchShape.bind();
        registerShapeRestore(benchShape::close);

        BambooTableShape tableShape = manage(new BambooTableShape());
        BlockBehaviors.register(Key.of(BambooTableStructure.ID), (block, section) -> new BambooTableBehavior(block, this));
        ItemBehaviors.register(Key.of(BambooTableStructure.ID), (pack, path, id, section) -> new BambooTableItemBehavior());
        getServer().getPluginManager().registerEvents(BambooTableStructure.createBreakListener(), this);
        getServer().getPluginManager().registerEvents(tableShape, this);
        tableShape.bind();
        registerShapeRestore(tableShape::close);

        CornStringShape cornShape = manage(new CornStringShape());
        getServer().getPluginManager().registerEvents(cornShape, this);
        cornShape.bind();
        registerShapeRestore(cornShape::close);

        registerBlockShape("kaleidoscope_chinesefood:candied_golden_apple_skewer_upright", state -> {
            int count = state.get(state.<Integer>getProperty("count"));
            return count > 4
                    ? new double[][] {{-4, 0, -4, 20, 20, 20}}
                    : new double[][] {{0, 0, 0, 16, 20, 16}};
        }, false);
        registerBlockShape("kaleidoscope_chinesefood:candied_golden_apple_skewer_side",
                state -> new double[][] {{0, 0, 0, 16, 24, 16}}, false);

        CandiedSkewerTempt skewerTempt = manage(new CandiedSkewerTempt(this));
        getServer().getPluginManager().registerEvents(skewerTempt, this);
        skewerTempt.attachLoaded();

        BlockHudService.instance().register(this, ChineseFoodBlockHud::provide);
    }

    private void registerRecipeCommand() {
        String command = commandName() + "recipe";
        String permission = namespace() + ".recipe.browse";
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(command, new BasicCommand() {
                    @Override
                    public void execute(CommandSourceStack source, String[] args) {
                        CommandSender sender = source.getSender();
                        if (!sender.hasPermission(permission)) {
                            sender.sendMessage("没有配方浏览权限");
                            return;
                        }
                        if (!(sender instanceof Player player)) {
                            sender.sendMessage("该命令仅限玩家使用");
                            return;
                        }
                        if (args.length > 0 && RecipeHub.hasStation(namespace(), args[0])) {
                            RecipeHub.openStation(player, namespace(), args[0]);
                        } else {
                            RecipeHub.openAddon(player, namespace());
                        }
                    }

                    @Override
                    public Collection<String> suggest(CommandSourceStack source, String[] args) {
                        if (args.length <= 1) {
                            String prefix = args.length == 1 ? args[0].toLowerCase(Locale.ROOT) : "";
                            return additionalStations().stream()
                                    .filter(id -> id.startsWith(prefix))
                                    .sorted()
                                    .toList();
                        }
                        return List.of();
                    }

                    @Override
                    public String permission() {
                        return permission;
                    }
                }));
    }

    @Override
    public void onDisable() {
        RuntimeException failure = null;
        try {
            BannerTextDisplay.close(this);
            this.loadedFreezers.forEach(FreezerController::closeViews);
            this.loadedFreezers.clear();
        } catch (RuntimeException error) {
            failure = error;
        }
        try {
            LegacyMigrationRegistry.instance().unregisterAll(this);
            CookeryExtensionRegistry.instance().unregisterAll(this);
            super.onDisable();
        } catch (RuntimeException error) {
            if (failure == null) {
                failure = error;
            } else {
                failure.addSuppressed(error);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    // Isolates optional Kitchen tag registry access from the no-Kitchen runtime path.
    private static final class KitchenTagBridge {
        static boolean collect(Key tag, Iterable<Key> itemIds, Set<String> out) {
            var registry = net.kaleidoscope.cookery.api.ItemTags.instance();
            if (!registry.exists(tag)) {
                return false;
            }
            for (Key itemId : itemIds) {
                if (registry.matchesId(tag, itemId)) {
                    out.add(itemId.asString());
                }
            }
            return true;
        }
    }
}
