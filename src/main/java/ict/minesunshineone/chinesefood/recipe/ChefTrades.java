package ict.minesunshineone.chinesefood.recipe;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import ict.minesunshineone.chinesefood.compat.CompatBridge.ChefTradeSpec;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import net.kaleidoscope.cookery.recipe.ApplianceType;
import net.kaleidoscope.cookery.util.RecipeUtils;
import net.kaleidoscope.lib.plugin.FeatureSwitches;
import net.kaleidoscope.lib.plugin.RetainingSectionParser;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.plugin.config.lifecycle.LoadingStage;
import net.momirealms.craftengine.core.plugin.config.lifecycle.LoadingStages;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Source listings enter the genuine Chef pool before native selection, stock and XP handling. */
public final class ChefTrades extends RetainingSectionParser implements Listener, AutoCloseable {
    public static final Key TYPE = Key.of("kaleidoscope_chinesefood:chef_trades");
    public static final String CHEF_ID = "kaleidoscope_cookery:chef";

    public record SourceRecipeInfo(ApplianceType appliance, Key dish, List<Key> ingredients) { }

    public record TradeView(
            Key id,
            String profession,
            int level,
            Key input,
            int inputCount,
            Key result,
            int resultCount,
            int maxUses,
            int xp,
            float multiplier,
            boolean enchanted,
            SourceRecipeInfo sourceRecipe) { }

    private final JavaPlugin plugin;
    private final BooleanSupplier naturalChefs;
    private final CompatBridge.ChefTradeService nativeTrades;
    private final AutoCloseable hooks;
    private final LoadingStage stage = new LoadingStage("chinesefood chef trades");
    private final List<ChefTradeSpec> pending = new ArrayList<>();
    private final List<TradeView> pendingViews = new ArrayList<>();
    private volatile List<ChefTradeSpec> entries = List.of();
    private volatile List<TradeView> views = List.of();
    private final Map<Object, ChefTradeSpec> costs = Collections.synchronizedMap(new WeakHashMap<>());
    private final AtomicBoolean previewLogged = new AtomicBoolean();

    public ChefTrades(JavaPlugin plugin) {
        this.plugin = plugin;
        this.naturalChefs = plugin instanceof FeatureSwitches.Provider provider
                ? provider.features().bind("chef-natural-spawn") : () -> true;
        this.nativeTrades = CompatBridge.get().chefTrades();
        this.hooks = this.nativeTrades.installHooks(
                () -> this.plugin.isEnabled() && active(),
                () -> this.plugin.isEnabled() && hasCosts(),
                this::pool,
                this::offer,
                this::match,
                this::projectOffers);
    }

    private static boolean chef(Villager.Profession profession) {
        String id = profession.getKey().toString();
        return CHEF_ID.equals(id) || "kaleidoscopecookery:chef".equals(id);
    }

    // Keep stove POIs available to existing chefs. Only block new employment, not restocking or job loss.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void employed(VillagerCareerChangeEvent event) {
        if (event.getReason() == VillagerCareerChangeEvent.ChangeReason.EMPLOYED
                && !this.naturalChefs.getAsBoolean() && chef(event.getProfession())
                && !chef(event.getEntity().getProfession())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void spawned(CreatureSpawnEvent event) {
        if (!(event.getEntity() instanceof Villager villager) || this.naturalChefs.getAsBoolean()) return;
        var reason = event.getSpawnReason();
        if ((reason == CreatureSpawnEvent.SpawnReason.NATURAL || reason == CreatureSpawnEvent.SpawnReason.CHUNK_GEN)
                && chef(villager.getProfession())) {
            // Keep the village population; do not touch loaded, summoned or cured villagers.
            villager.setProfession(Villager.Profession.NONE);
        }
    }

    public boolean active() {
        return !this.entries.isEmpty();
    }

    public boolean hasCosts() {
        return !this.costs.isEmpty();
    }

    public List<TradeView> snapshot() {
        return this.views;
    }

    @Override
    public Key type() {
        return TYPE;
    }

    @Override
    public String[] sectionId() {
        return new String[] {TYPE.asString()};
    }

    @Override
    public LoadingStage loadingStage() {
        return this.stage;
    }

    @Override
    public List<LoadingStage> dependencies() {
        return List.of(LoadingStages.ITEM, LoadingStages.IMAGE);
    }

    @Override
    public int count() {
        return this.pending.size();
    }

    @Override
    public void preProcess() {
        this.pending.clear();
        this.pendingViews.clear();
        clearIdToPath();
    }

    @Override
    protected void parseSection(Pack pack, Path path, Key id, ConfigSection section) {
        if (!id.namespace().equals(TYPE.namespace())) {
            throw new IllegalArgumentException("Chef trade must use addon namespace");
        }
        String profession = section.getNonNullIdentifier("profession").asString();
        int level = section.getInt("level", 1);
        int inputCount = section.getInt("input-count", 1);
        int resultCount = section.getInt("result-count", 1);
        int maxUses = section.getInt("max-uses", 16);
        int xp = section.getInt("villager-xp", 2);
        float multiplier = section.getFloat("price-multiplier", 0.05f);
        Key input = section.getNonNullIdentifier("input");
        Key result = section.getNonNullIdentifier("result");
        if (level < 1 || level > 5 || inputCount < 1 || inputCount > 64 || resultCount < 1 || resultCount > 64
                || maxUses < 1 || xp < 0 || !Float.isFinite(multiplier) || multiplier < 0) {
            throw new IllegalArgumentException("Invalid chef trade counts/price");
        }
        Item cost = Item.byId(input);
        Item output = Item.byId(result);
        if (cost == null || cost.isEmpty() || output == null || output.isEmpty()) {
            return;
        }
        output = output.copyWithCount(resultCount);
        ConfigSection book = section.getSection("source-recipe");
        SourceRecipeInfo recipeInfo = null;
        if (book != null) {
            Plugin kitchen = Bukkit.getPluginManager().getPlugin("KaleidoscopeCookeryPlugin");
            if (kitchen == null || !kitchen.isEnabled()) {
                return;
            }
            ApplianceType appliance = ApplianceType.valueOf(book.getNonNullString("appliance").toUpperCase(Locale.ROOT));
            Key dish = book.getNonNullIdentifier("result");
            List<Key> ingredients = book.getStringList("ingredients").stream().map(Key::of).toList();
            Item dishItem = Item.byId(dish);
            if (dishItem == null || dishItem.isEmpty() || ingredients.stream().anyMatch(key -> {
                Item value = Item.byId(key);
                return value == null || value.isEmpty();
            })) {
                return;
            }
            ItemStack stack = ItemStackUtils.getBukkitStack(output);
            RecipeUtils.setSourceRecipeItem(stack, appliance, dish, ingredients);
            output = ItemStackUtils.wrap(stack);
            recipeInfo = new SourceRecipeInfo(appliance, dish, List.copyOf(ingredients));
        }
        boolean enchanted = section.getBoolean("source-enchanted-equipment", false);
        if (enchanted && (!input.equals(Key.of("minecraft:emerald")) || resultCount != 1)) {
            throw new IllegalArgumentException("Enchanted Chef trade requires emeralds and one result");
        }
        CompatBridge.BuiltTrade built = this.nativeTrades.buildTrade(cost.copyWithCount(inputCount), output, maxUses, xp, multiplier);
        this.pending.add(new ChefTradeSpec(
                id, profession, level, input, inputCount, result, resultCount, maxUses, xp, multiplier,
                built.trade(), built.holder(), built.costStack(), built.resultStack(), enchanted));
        this.pendingViews.add(new TradeView(
                id, profession, level, input, inputCount, result, resultCount, maxUses, xp, multiplier,
                enchanted, recipeInfo));
    }

    @Override
    public void postProcess() {
        List<ChefTradeSpec> snapshot = List.copyOf(this.pending);
        this.entries = snapshot;
        this.views = List.copyOf(this.pendingViews);
        this.nativeTrades.syncLegacyTrades(snapshot, pair -> {
            if (pair instanceof Object[] items && items.length == 2 && items[1] instanceof ChefTradeSpec spec) {
                this.costs.put(items[0], spec);
            }
        });
    }

    private boolean profession(ChefTradeSpec entry, Villager villager) {
        String actual = villager.getProfession().getKey().toString();
        return actual.equals(entry.profession())
                || actual.equals(entry.profession().replace("kaleidoscope_cookery:", "kaleidoscopecookery:"));
    }

    private Object pool(Object raw, Object original) {
        if (!(EntityProxy.INSTANCE.getBukkitEntity(raw) instanceof Villager villager)
                || !Bukkit.isOwnedByCurrentRegion(villager)) {
            return original;
        }
        List<Object> holders = null;
        if (CompatBridge.get().ownsChef() && villager.getProfession().getKey().toString().equals(CHEF_ID)) {
            holders = new ArrayList<>();
        }
        for (ChefTradeSpec entry : this.entries) {
            if (villager.getVillagerLevel() == entry.level() && profession(entry, villager)) {
                if (holders == null) {
                    holders = new ArrayList<>(this.nativeTrades.holders(original));
                }
                if (!holders.contains(entry.holder())) {
                    holders.add(entry.holder());
                }
            }
        }
        return holders == null ? original : this.nativeTrades.holderSet(holders);
    }

    private Object offer(Object trade, Object offer, Object context) {
        for (ChefTradeSpec entry : this.entries) {
            if (entry.trade() == trade) {
                if (entry.enchanted()) {
                    return this.nativeTrades.createEnchantedEquipmentOffer(
                            context, entry.resultStack(), entry.inputCount(), entry.maxUses(), entry.xp(), entry.multiplier());
                }
                this.costs.put(offer, entry);
                break;
            }
        }
        return offer;
    }

    private Boolean match(Object offer, Object rawFirst, Object rawSecond) {
        ChefTradeSpec source = this.costs.get(offer);
        Item first = ItemStackUtils.wrap(ItemStackUtils.asCraftMirror(rawFirst));
        if (source == null) {
            for (ChefTradeSpec entry : this.entries) {
                if (first.id().equals(entry.input()) && profile(offer, entry)) {
                    source = entry;
                    this.costs.put(offer, entry);
                    break;
                }
            }
        }
        if (source == null || !profile(offer, source)) {
            return null;
        }
        Item second = ItemStackUtils.wrap(ItemStackUtils.asCraftMirror(rawSecond));
        return first.id().equals(source.input()) && first.count() >= this.nativeTrades.costCount(offer) && second.isEmpty();
    }

    private Object projectOffers(Object player, int menuId, Object offers) {
        List<ChefTradeSpec> snapshot = this.entries;
        try {
            return this.nativeTrades.projectOffers(player, menuId, offers, (chef, offer) -> {
                ChefTradeSpec own = this.costs.get(offer);
                if (own != null && (!profession(own, chef) || !profile(offer, own))) {
                    return null;
                }
                if (own == null) {
                    for (ChefTradeSpec entry : snapshot) {
                        if (profession(entry, chef) && profile(offer, entry)) {
                            own = entry;
                            break;
                        }
                    }
                }
                if (own == null || own.input().namespace().equals("minecraft")) {
                    return null;
                }
                return Item.byId(own.input());
            });
        } catch (RuntimeException failure) {
            if (this.previewLogged.compareAndSet(false, true)) {
                this.plugin.getLogger().log(Level.WARNING,
                        "Chef preview unchanged after an unsupported packet projection", failure);
            }
            return offers;
        }
    }

    private boolean profile(Object offer, ChefTradeSpec entry) {
        return this.nativeTrades.profile(offer, entry.costStack(), entry.resultStack(), entry.maxUses(), entry.xp(), entry.multiplier());
    }

    @EventHandler
    public void reload(CraftEngineReloadEvent event) {
        if (!active()) {
            return;
        }
        Registry<Villager.Profession> registry = Registry.VILLAGER_PROFESSION;
        long providers = registry.stream().filter(value -> this.entries.stream().anyMatch(entry ->
                value.getKey().toString().equals(entry.profession())
                        || value.getKey().toString().equals(entry.profession().replace("kaleidoscope_cookery:", "kaleidoscopecookery:")))).count();
        this.plugin.getLogger().info("Chef trade definitions=" + this.entries.size()
                + " native profession providers=" + providers
                + (providers == 0 ? "; inactive until Kitchen supplies the chef profession" : ""));
    }

    @Override
    public void close() {
        this.entries = List.of();
        this.views = List.of();
        this.costs.clear();
        this.nativeTrades.clearLegacyTrades();
        HandlerList.unregisterAll(this);
        try {
            this.hooks.close();
        } catch (Exception error) {
            throw new IllegalStateException("Cannot close chef trade hooks", error);
        }
    }
}
