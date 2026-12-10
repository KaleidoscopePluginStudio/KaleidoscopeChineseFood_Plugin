package ict.minesunshineone.chinesefood.compat;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Compat-side singleton implementing {@link CompatBridge}.
 * Runtime sub-services are lazily instantiated so Paper bootstrap never touches Bukkit/CraftServer.
 */
public final class CompatServices implements CompatBridge {
    private static final CompatServices INSTANCE = new CompatServices();

    private volatile ChefTradeServiceImpl chefTrades;
    private volatile StrawBedCompat strawBed;
    private volatile LavaSwimCompat lavaSwim;
    private volatile LanternCompat lanterns;
    private volatile FirecrackerCompat firecrackers;
    private volatile CroakerNativeCompat croakers;
    private volatile FuDoorCompat fuDoor;
    private volatile BowlContainerCompat bowlContainers;
    private volatile BlockUtilCompat blocks;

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
        ChefTradeServiceImpl current = this.chefTrades;
        if (current == null) {
            synchronized (this) {
                if (this.chefTrades == null) {
                    this.chefTrades = new ChefTradeServiceImpl();
                }
                current = this.chefTrades;
            }
        }
        return current;
    }

    @Override
    public StrawBedService strawBed() {
        StrawBedCompat current = this.strawBed;
        if (current == null) {
            synchronized (this) {
                if (this.strawBed == null) {
                    this.strawBed = new StrawBedCompat();
                }
                current = this.strawBed;
            }
        }
        return current;
    }

    @Override
    public LavaSwimService lavaSwim() {
        LavaSwimCompat current = this.lavaSwim;
        if (current == null) {
            synchronized (this) {
                if (this.lavaSwim == null) {
                    this.lavaSwim = new LavaSwimCompat();
                }
                current = this.lavaSwim;
            }
        }
        return current;
    }

    @Override
    public LanternService lanterns() {
        LanternCompat current = this.lanterns;
        if (current == null) {
            synchronized (this) {
                if (this.lanterns == null) {
                    this.lanterns = new LanternCompat();
                }
                current = this.lanterns;
            }
        }
        return current;
    }

    @Override
    public FirecrackerService firecrackers() {
        FirecrackerCompat current = this.firecrackers;
        if (current == null) {
            synchronized (this) {
                if (this.firecrackers == null) {
                    this.firecrackers = new FirecrackerCompat();
                }
                current = this.firecrackers;
            }
        }
        return current;
    }

    @Override
    public CroakerNativeService croakers() {
        CroakerNativeCompat current = this.croakers;
        if (current == null) {
            synchronized (this) {
                if (this.croakers == null) {
                    this.croakers = new CroakerNativeCompat();
                }
                current = this.croakers;
            }
        }
        return current;
    }

    @Override
    public FuDoorService fuDoor() {
        FuDoorCompat current = this.fuDoor;
        if (current == null) {
            synchronized (this) {
                if (this.fuDoor == null) {
                    this.fuDoor = new FuDoorCompat();
                }
                current = this.fuDoor;
            }
        }
        return current;
    }

    @Override
    public BowlContainerService bowlContainers() {
        BowlContainerCompat current = this.bowlContainers;
        if (current == null) {
            synchronized (this) {
                if (this.bowlContainers == null) {
                    this.bowlContainers = new BowlContainerCompat();
                }
                current = this.bowlContainers;
            }
        }
        return current;
    }

    @Override
    public BlockUtilService blocks() {
        BlockUtilCompat current = this.blocks;
        if (current == null) {
            synchronized (this) {
                if (this.blocks == null) {
                    this.blocks = new BlockUtilCompat();
                }
                current = this.blocks;
            }
        }
        return current;
    }
}
