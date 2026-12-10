package ict.minesunshineone.chinesefood.compat;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Compat-side singleton implementing {@link CompatBridge}.
 * Loaded once via {@link CompatBridge#get()} and wired across MC 1.21.1-26.3.
 */
public final class CompatServices implements CompatBridge {
    private static final CompatServices INSTANCE = new CompatServices();

    private final ChefTradeServiceImpl chefTrades = new ChefTradeServiceImpl();
    private final StrawBedCompat strawBed = new StrawBedCompat();
    private final LavaSwimCompat lavaSwim = new LavaSwimCompat();
    private final LanternCompat lanterns = new LanternCompat();
    private final FirecrackerCompat firecrackers = new FirecrackerCompat();
    private final CroakerNativeCompat croakers = new CroakerNativeCompat();
    private final FuDoorCompat fuDoor = new FuDoorCompat();
    private final BowlContainerCompat bowlContainers = new BowlContainerCompat();
    private final BlockUtilCompat blocks = new BlockUtilCompat();

    private CompatServices() { }

    public static CompatBridge instance() {
        return INSTANCE;
    }

    @Override
    public void bootstrapChef(BootstrapContext context) {
        ChefBootstrapCompat.register(context);
    }

    @Override
    public boolean ownsChef() {
        return ChefRegistryCompat.ownsChef();
    }

    @Override
    public AutoCloseable createChefMetadata() {
        return new ChefMetadataCompat();
    }

    @Override
    public AutoCloseable createChefWorkplaces(JavaPlugin plugin) {
        ChefWorkplaces workplaces = new ChefWorkplaces(plugin);
        plugin.getServer().getPluginManager().registerEvents(workplaces, plugin);
        return workplaces;
    }

    @Override
    public AutoCloseable createChefAppearance() {
        return new ChefAppearanceCompat();
    }

    @Override
    public AutoCloseable createCroakerSpawns(JavaPlugin plugin) {
        return new CroakerSpawnsCompat(plugin);
    }

    @Override
    public AutoCloseable createCroakerGameplay(JavaPlugin plugin) {
        return new CroakerGameplayCompat(plugin);
    }

    @Override
    public ChefTradeService chefTrades() {
        return this.chefTrades;
    }

    @Override
    public StrawBedService strawBed() {
        return this.strawBed;
    }

    @Override
    public LavaSwimService lavaSwim() {
        return this.lavaSwim;
    }

    @Override
    public LanternService lanterns() {
        return this.lanterns;
    }

    @Override
    public FirecrackerService firecrackers() {
        return this.firecrackers;
    }

    @Override
    public CroakerNativeService croakers() {
        return this.croakers;
    }

    @Override
    public FuDoorService fuDoor() {
        return this.fuDoor;
    }

    @Override
    public BowlContainerService bowlContainers() {
        return this.bowlContainers;
    }

    @Override
    public BlockUtilService blocks() {
        return this.blocks;
    }
}
