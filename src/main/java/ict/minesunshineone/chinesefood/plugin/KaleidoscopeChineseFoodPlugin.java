package ict.minesunshineone.chinesefood.plugin;

import ict.minesunshineone.chinesefood.block.BambooBenchShape;
import ict.minesunshineone.chinesefood.block.BambooEggRules;
import ict.minesunshineone.chinesefood.block.BambooTableListener;
import ict.minesunshineone.chinesefood.block.BambooTableShape;
import ict.minesunshineone.chinesefood.block.BambooTableStructure;
import ict.minesunshineone.chinesefood.block.BannerGroups;
import ict.minesunshineone.chinesefood.block.BannerListener;
import ict.minesunshineone.chinesefood.block.BowlContainers;
import ict.minesunshineone.chinesefood.block.BowlStackListener;
import ict.minesunshineone.chinesefood.block.BowlStackShape;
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
import ict.minesunshineone.chinesefood.effect.FoodEffectProfiles;
import ict.minesunshineone.chinesefood.effect.KitchenEffectMigration;
import ict.minesunshineone.chinesefood.effect.LavaSwimEffects;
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
import ict.minesunshineone.chinesefood.recipe.RiceBowlNativeRecipes;
import ict.minesunshineone.chinesefood.recipe.RiceBowlRecipe;
import ict.minesunshineone.chinesefood.recipe.SourceRecipeUnlocks;
import ict.minesunshineone.chinesefood.ui.ChineseFoodRecipeGuide;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.cookery.api.CookeryExtensionRegistry;
import net.kaleidoscope.lib.block.StateBlockShape;
import net.kaleidoscope.lib.consumption.ConsumptionService;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.plugin.InstantSmeltingPolicy;
import net.kaleidoscope.lib.plugin.LegacyMigrationRegistry;
import net.momirealms.craftengine.core.block.behavior.BlockBehaviors;
import net.momirealms.craftengine.core.item.behavior.ItemBehaviors;
import net.momirealms.craftengine.core.item.recipe.RecipeSerializers;
import net.momirealms.craftengine.core.registry.BuiltInRegistries;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class KaleidoscopeChineseFoodPlugin extends AddonPlugin {
    private final Set<FreezerController> loadedFreezers = ConcurrentHashMap.newKeySet();

    private AutoCloseable chefMetadata;
    private AutoCloseable chefWorkplaces;
    private AutoCloseable chefAppearance;
    private AutoCloseable croakerSpawns;
    private AutoCloseable croakerGameplay;
    private CroakerProjection croakers;
    private StrawBedSleep bedSleep;
    private AutoCloseable bedHooks;
    private StateBlockShape bedShape;
    private StateBlockShape bannerShape;
    private StateBlockShape coupletShape;
    private RiceBowlNativeRecipes riceBowlNative;
    private StateBlockShape firecrackerShape;
    private StateBlockShape lanternShape;
    private KongmingLanterns lanterns;
    private AutoCloseable lanternHooks;
    private AutoCloseable firecrackerHooks;
    private LavaSwimEffects effects;
    private AutoCloseable lavaHooks;
    private FoodEffectProfiles foodEffects;
    private BambooBenchShape benchShape;
    private BambooTableShape tableShape;
    private CornStringShape cornShape;
    private FuUpdates fuUpdates;
    private StateBlockShape fuShape;
    private PickleJarRecipes pickles;
    private PickleJarShape shape;
    private FreezerRecipes freezers;
    private ConditionalCraftingRecipes conditionalCrafting;
    private ChefTrades chefTrades;
    private BowlContainers bowlContainers;
    private BowlStackShape bowlShape;
    private MidAutumnGift midAutumn;
    private MooncakeShape mooncakeShape;
    private MooncakeFood mooncakeFood;
    private StateBlockShape eggplantShape;
    private StateBlockShape saltShape;
    private StateBlockShape bambooEggShape;
    private StateBlockShape goldenPlateShape;
    private StateBlockShape enchantedPlateShape;

    @Override
    public String namespace() {
        return "kaleidoscope_chinesefood";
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
        this.chefMetadata = compat.createChefMetadata();
        super.onEnable();

        InstantSmeltingPolicy.instance().registerBlockBudgetOverride(this, this::isEnabled);
        LegacyMigrationRegistry.instance().register(this, KitchenEffectMigration.LEGACY, KitchenEffectMigration::migrate);
        CookeryExtensionRegistry.instance().registerTeapotCadencePrefix(
                this, "kaleidoscope_chinesefood:imported/kaleidoscope_chinesefood/teapot/");

        this.foodEffects = new FoodEffectProfiles(this);
        registerManagedParser(this.foodEffects);
        registerConsumption(this::onFoodConsumed, (actor, food) -> {
            onFoodConsumed(actor, food);
            onFoodAfterConsumed(actor, food);
        });
        ConsumptionService.instance().registerAfter(this, this::onFoodAfterConsumed);

        this.chefWorkplaces = compat.createChefWorkplaces(this);
        getServer().getPluginManager().registerEvents(new SourceRecipeUnlocks(this), this);
        getServer().getPluginManager().registerEvents(new YellowCroakers(), this);
        this.croakerGameplay = compat.createCroakerGameplay(this);
        this.croakerSpawns = compat.createCroakerSpawns(this);
        this.croakers = new CroakerProjection(this);

        Key riceBowlId = RiceBowlRecipe.ID;
        if (BuiltInRegistries.RECIPE_SERIALIZER.getValue(riceBowlId) == null) {
            RecipeSerializers.register(riceBowlId, new RiceBowlRecipe.Serializer());
        }
        this.riceBowlNative = new RiceBowlNativeRecipes(this);
        getServer().getPluginManager().registerEvents(this.riceBowlNative, this);

        this.fuUpdates = new FuUpdates(this);
        Key coupletId = Key.of(CoupletGroups.ID);
        BlockBehaviors.register(coupletId, (block, section) -> new CoupletBehavior(block, this, this.fuUpdates));
        ItemBehaviors.register(coupletId, (pack, path, id, section) -> new CoupletItemBehavior(this::isEnabled));
        this.coupletShape = new StateBlockShape(coupletId.asString(), state -> {
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            return switch (facing) {
                case NORTH -> new double[][] {{4, 0, 15.9, 12, 16, 16}};
                case SOUTH -> new double[][] {{4, 0, 0, 12, 16, 0.1}};
                case EAST -> new double[][] {{0, 0, 4, 0.1, 16, 12}};
                case WEST -> new double[][] {{15.9, 0, 4, 16, 16, 12}};
                default -> throw new IllegalStateException("Couplet facing");
            };
        }, false);
        getServer().getPluginManager().registerEvents(this.coupletShape, this);
        this.coupletShape.bind();
        getServer().getPluginManager().registerEvents(new CoupletListener(), this);

        this.lanterns = new KongmingLanterns(this);
        this.lanternHooks = compat.lanterns().installDispenserHooks(this::isEnabled, this.lanterns::dispense);
        getServer().getPluginManager().registerEvents(this.lanterns, this);
        Key lanternId = Key.of(KongmingLanterns.ID);
        BlockBehaviors.register(lanternId, (block, section) -> new KongmingLanternBehavior(block, this, this.lanterns));
        ItemBehaviors.register(lanternId, (pack, path, id, section) ->
                new net.kaleidoscope.lib.block.GuardedBlockItemBehavior(lanternId, lanternId));
        this.lanternShape = new StateBlockShape(lanternId.asString(),
                state -> new double[][] {{2, 0, 2, 14, 16, 14}}, true);
        getServer().getPluginManager().registerEvents(this.lanternShape, this);
        this.lanternShape.bind();

        FirecrackerProjectiles firecrackers = new FirecrackerProjectiles(this);
        this.firecrackerHooks = compat.firecrackers().installHooks(
                this::isEnabled, firecrackers::hit, firecrackers::skipNativeHit);
        Key firecrackerId = Key.of(FirecrackerEffects.ID);
        BlockBehaviors.register(firecrackerId, (block, section) -> new FirecrackerBehavior(block, this));
        ItemBehaviors.register(firecrackerId, (pack, path, id, section) -> new FirecrackerItemBehavior(firecrackers));
        this.firecrackerShape = new StateBlockShape(firecrackerId.asString(),
                state -> new double[][] {{6, 0, 6, 10, 8, 10}}, true);
        getServer().getPluginManager().registerEvents(this.firecrackerShape, this);
        this.firecrackerShape.bind();

        BlockBehaviors.register(Key.of(BannerGroups.ID), (block, section) -> new BannerBehavior(block, this, this.fuUpdates));
        ItemBehaviors.register(Key.of(BannerGroups.ID), (pack, path, id, section) -> new BannerItemBehavior(this::isEnabled));
        this.bannerShape = new StateBlockShape(BannerGroups.ID, state -> {
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            return switch (facing) {
                case NORTH -> new double[][] {{0, 2, 15.9, 16, 10, 16}};
                case SOUTH -> new double[][] {{0, 2, 0, 16, 10, 0.1}};
                case EAST -> new double[][] {{0, 2, 0, 0.1, 10, 16}};
                case WEST -> new double[][] {{15.9, 2, 0, 16, 10, 16}};
                default -> throw new IllegalStateException("Banner facing");
            };
        }, false);
        getServer().getPluginManager().registerEvents(this.bannerShape, this);
        this.bannerShape.bind();
        getServer().getPluginManager().registerEvents(new BannerListener(), this);

        this.bedSleep = new StrawBedSleep(this);
        BlockBehaviors.register(Key.of(StrawBedStructure.ID), (block, section) -> new StrawBedBehavior(block, this.bedSleep));
        ItemBehaviors.register(Key.of(StrawBedStructure.ID), (pack, path, id, section) -> new StrawBedItemBehavior(this::isEnabled));
        getServer().getPluginManager().registerEvents(this.bedSleep, this);
        this.bedHooks = compat.strawBed().installHooks(
                this::isEnabled,
                this.bedSleep::hasOrientation,
                this.bedSleep::hasSleepers,
                this.bedSleep::start,
                this.bedSleep::position,
                this.bedSleep::valid,
                this.bedSleep::orientation,
                this.bedSleep::tick);
        this.bedShape = new StateBlockShape(StrawBedStructure.ID, StrawBedStructure::boxes, true);
        getServer().getPluginManager().registerEvents(this.bedShape, this);
        this.bedShape.bind();

        this.bowlContainers = new BowlContainers();
        for (String plate : List.of(ApplePlatterBehavior.GOLDEN, ApplePlatterBehavior.ENCHANTED)) {
            BlockBehaviors.register(Key.of(plate), (block, section) ->
                    new ApplePlatterBehavior(block, plate.equals(ApplePlatterBehavior.ENCHANTED)));
            ItemBehaviors.register(Key.of(plate), (pack, path, id, section) -> new GuardedBlockItemBehavior(Key.of(plate)));
            StateBlockShape plateShape = new StateBlockShape(plate,
                    state -> new double[][] {{4, 0, 4, 12, 2, 12}, {6, 2, 6, 10, 4, 10}, {1, 4, 1, 15, 6, 15}}, true);
            if (plate.equals(ApplePlatterBehavior.GOLDEN)) {
                this.goldenPlateShape = plateShape;
            } else {
                this.enchantedPlateShape = plateShape;
            }
            getServer().getPluginManager().registerEvents(plateShape, this);
            plateShape.bind();
        }

        String bambooEgg = BambooEggBehavior.ID;
        BlockBehaviors.register(Key.of(bambooEgg), (block, section) -> new BambooEggBehavior(block));
        ItemBehaviors.register(Key.of(bambooEgg), (pack, path, id, section) -> new GuardedBlockItemBehavior(Key.of(bambooEgg)));
        this.bambooEggShape = new StateBlockShape(bambooEgg,
                state -> BambooEggRules.boxes(state.get(state.<Integer>getProperty("count")),
                        state.get(state.<Direction>getProperty("facing"))),
                true);
        getServer().getPluginManager().registerEvents(this.bambooEggShape, this);
        this.bambooEggShape.bind();

        BlockBehaviors.register(Key.of(FuBehavior.ID), (block, section) -> new FuBehavior(block, this.fuUpdates));
        ItemBehaviors.register(Key.of(FuBehavior.ID), (pack, path, id, section) -> new FuItemBehavior());
        this.fuShape = new StateBlockShape(FuBehavior.ID,
                state -> FuRules.boxes(state.get(state.<String>getProperty("fu_state")),
                        state.get(state.<Direction>getProperty("facing"))),
                false);
        getServer().getPluginManager().registerEvents(this.fuUpdates, this);
        getServer().getPluginManager().registerEvents(this.fuShape, this);
        this.fuShape.bind();

        getServer().getPluginManager().registerEvents(new WallDecorationBucket(this), this);
        BlockBehaviors.register(Key.of(EggplantBehavior.ID), EggplantBehavior::new);
        BlockBehaviors.register(Key.of(SaltBehavior.ID), (block, section) -> new SaltBehavior(block));
        ItemBehaviors.register(Key.of(SaltBehavior.ITEM), (pack, path, id, section) -> new SaltItemBehavior());
        this.eggplantShape = new StateBlockShape(EggplantBehavior.ID,
                state -> new double[][] {{0, 0, 0, 16, state.get(state.<Integer>getProperty("age")) + 2, 16}}, false);
        this.saltShape = new StateBlockShape(SaltBehavior.ID,
                state -> SaltRules.boxes(state.get(state.<Integer>getProperty("stack_count")),
                        state.get(state.<Direction>getProperty("facing")).name().toLowerCase(Locale.ROOT)),
                true);
        getServer().getPluginManager().registerEvents(this.eggplantShape, this);
        this.eggplantShape.bind();
        getServer().getPluginManager().registerEvents(this.saltShape, this);
        this.saltShape.bind();

        Plugin kitchen = getServer().getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
        if (kitchen != null && kitchen.isEnabled()) {
            getServer().getPluginManager().registerEvents(new EggplantSickleListener(), this);
        }

        Key optionalRecipe = OptionalShapelessSerializer.ID;
        this.conditionalCrafting = new ConditionalCraftingRecipes();
        registerManagedParser(this.conditionalCrafting);
        getServer().getPluginManager().registerEvents(this.conditionalCrafting, this);

        this.chefAppearance = compat.createChefAppearance();
        this.chefTrades = new ChefTrades(this);
        registerManagedParser(this.chefTrades);
        getServer().getPluginManager().registerEvents(this.chefTrades, this);
        if (BuiltInRegistries.RECIPE_SERIALIZER.getValue(optionalRecipe) == null) {
            RecipeSerializers.register(optionalRecipe, new OptionalShapelessSerializer());
        }

        this.effects = new LavaSwimEffects(this);
        this.lavaHooks = compat.lavaSwim().installHooks(
                () -> isEnabled() && this.effects != null && this.effects.needed(),
                this.effects::nativeOverride);
        this.effects.start();

        this.midAutumn = new MidAutumnGift(this);
        getServer().getPluginManager().registerEvents(this.midAutumn, this);
        this.midAutumn.start();

        MooncakeMold mold = new MooncakeMold();
        ConsumptionService.instance().registerReplacement(this, 50, mold::replace);
        getServer().getPluginManager().registerEvents(mold, this);

        this.shape = new PickleJarShape();
        this.bowlShape = new BowlStackShape();
        this.mooncakeShape = new MooncakeShape();

        this.pickles = new PickleJarRecipes(this);
        registerManagedParser(this.pickles);
        BlockBehaviors.register(Key.of("kaleidoscope_chinesefood:pickle_jar"), (block, section) -> new PickleJarBehavior(block, this));
        getServer().getPluginManager().registerEvents(new PickleJarListener(), this);
        getServer().getPluginManager().registerEvents(this.shape, this);
        this.shape.bind();

        this.freezers = new FreezerRecipes(this);
        registerManagedParser(this.freezers);
        registerRecipeGuide(() -> ChineseFoodRecipeGuide.entries(this.pickles, this.freezers));
        BlockBehaviors.register(Key.of("kaleidoscope_chinesefood:freezer"), (block, section) -> new FreezerBehavior(block, this));
        ItemBehaviors.register(Key.of("kaleidoscope_chinesefood:freezer"),
                (pack, path, id, section) -> new FreezerItemBehavior(section.getNonNullIdentifier("block")));
        getServer().getPluginManager().registerEvents(new FreezerListener(), this);

        BlockBehaviors.register(Key.of("kaleidoscope_chinesefood:bowl_stack"), (block, section) -> new BowlStackBehavior(block, this));
        getServer().getPluginManager().registerEvents(new BowlStackListener(), this);
        getServer().getPluginManager().registerEvents(this.bowlShape, this);
        this.bowlShape.bind();

        BlockBehaviors.register(Key.of(MooncakeBehavior.BLOCK), (block, section) -> new MooncakeBehavior(block));
        ItemBehaviors.register(Key.of(MooncakeBehavior.ITEM), (pack, path, id, section) -> new MooncakeItemBehavior());
        getServer().getPluginManager().registerEvents(this.mooncakeShape, this);
        this.mooncakeShape.bind();

        this.mooncakeFood = new MooncakeFood(this);
        getServer().getPluginManager().registerEvents(this.mooncakeFood, this);

        this.benchShape = new BambooBenchShape();
        BlockBehaviors.register(Key.of(BambooBenchBehavior.ID), (block, section) -> new BambooBenchBehavior(block));
        getServer().getPluginManager().registerEvents(this.benchShape, this);
        this.benchShape.bind();

        this.tableShape = new BambooTableShape();
        BlockBehaviors.register(Key.of(BambooTableStructure.ID), (block, section) -> new BambooTableBehavior(block, this));
        ItemBehaviors.register(Key.of(BambooTableStructure.ID), (pack, path, id, section) -> new BambooTableItemBehavior());
        getServer().getPluginManager().registerEvents(new BambooTableListener(), this);
        getServer().getPluginManager().registerEvents(this.tableShape, this);
        this.tableShape.bind();

        this.cornShape = new CornStringShape();
        getServer().getPluginManager().registerEvents(this.cornShape, this);
        this.cornShape.bind();
    }

    private static void safeClose(AutoCloseable resource) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        } catch (RuntimeException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("Cannot close chinesefood resource", error);
        }
    }

    @Override
    public void onDisable() {
        RuntimeException failure = null;
        AutoCloseable[] resources = new AutoCloseable[] {
                this.chefAppearance,
                this.chefWorkplaces,
                this.chefTrades,
                this.croakers,
                this.croakerSpawns,
                this.croakerGameplay,
                this.midAutumn,
                this.conditionalCrafting,
                this.lanternHooks,
                this.lanterns,
                this.lanternShape,
                this.firecrackerHooks,
                this.bedHooks,
                this.bedSleep,
                this.bedShape,
                this.riceBowlNative,
                this.coupletShape,
                this.firecrackerShape,
                this.bannerShape,
                this.mooncakeShape,
                this.bowlShape,
                this.shape,
                this.benchShape,
                this.tableShape,
                this.cornShape,
                this.goldenPlateShape,
                this.enchantedPlateShape,
                this.bambooEggShape,
                this.fuUpdates,
                this.fuShape,
                this.saltShape,
                this.eggplantShape,
                this.lavaHooks
        };
        try {
            BannerTextDisplay.close(this);
            this.loadedFreezers.forEach(FreezerController::closeViews);
            this.loadedFreezers.clear();
        } catch (RuntimeException error) {
            failure = error;
        }
        for (AutoCloseable resource : resources) {
            try {
                safeClose(resource);
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        try {
            if (this.effects != null) {
                this.effects.close();
            }
        } catch (RuntimeException error) {
            if (failure == null) {
                failure = error;
            } else {
                failure.addSuppressed(error);
            }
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
}
