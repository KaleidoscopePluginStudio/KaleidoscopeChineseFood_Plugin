package ict.minesunshineone.chinesefood.compat;

import it.unimi.dsi.fastutil.ints.AbstractInt2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.IdentifierCompat;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.momirealms.craftengine.core.item.Item;

/**
 * MC 1.21.1-26.2 Chef trade adapter: installs a permanent delegating Int2ObjectMap wrapper
 * per profession in VillagerTrades.TRADES once and atomically swaps its immutable delegate on
 * reload/disable so Folia region threads never observe structural HashMap mutations at runtime.
 */
final class ChefTradeLegacy {
    private static final class LegacyTypes {
        static final Class<?> TRADES_CLASS = EntityClassResolver.resolve(
                "net.minecraft.world.entity.npc.villager.VillagerTrades",
                "net.minecraft.world.entity.npc.VillagerTrades");
        static final Class<?> LISTING_CLASS = EntityClassResolver.resolve(
                "net.minecraft.world.entity.npc.villager.VillagerTrades$ItemListing",
                "net.minecraft.world.entity.npc.VillagerTrades$ItemListing");

        private LegacyTypes() { }
    }

    /**
     * Thread-safe permanent wrapper stored in VillagerTrades.TRADES. All reads go through a single
     * volatile snapshot of an unmodifiable Int2ObjectMap containing immutable ItemListing[] arrays.
     */
    static final class DelegatingLevelMap extends AbstractInt2ObjectMap<Object> {
        private final Int2ObjectMap<Object> baseline;
        private final AtomicReference<Int2ObjectMap<Object>> delegate;

        DelegatingLevelMap(Int2ObjectMap<Object> baseline) {
            this.baseline = snapshotImmutable(baseline);
            this.delegate = new AtomicReference<>(this.baseline);
        }

        Int2ObjectMap<Object> baseline() {
            return this.baseline;
        }

        void swap(Int2ObjectMap<Object> next) {
            this.delegate.set(snapshotImmutable(next));
        }

        void restoreBaseline() {
            this.delegate.set(this.baseline);
        }

        private static Int2ObjectMap<Object> snapshotImmutable(Int2ObjectMap<Object> source) {
            if (source == null || source.isEmpty()) {
                return Int2ObjectMaps.emptyMap();
            }
            Int2ObjectOpenHashMap<Object> copy = new Int2ObjectOpenHashMap<>(source.size());
            for (Int2ObjectMap.Entry<Object> entry : source.int2ObjectEntrySet()) {
                copy.put(entry.getIntKey(), entry.getValue());
            }
            return Int2ObjectMaps.unmodifiable(copy);
        }

        @Override
        public Object get(int key) {
            return this.delegate.get().get(key);
        }

        @Override
        public boolean containsKey(int key) {
            return this.delegate.get().containsKey(key);
        }

        @Override
        public int size() {
            return this.delegate.get().size();
        }

        @Override
        public boolean isEmpty() {
            return this.delegate.get().isEmpty();
        }

        @Override
        public ObjectSet<Int2ObjectMap.Entry<Object>> int2ObjectEntrySet() {
            return this.delegate.get().int2ObjectEntrySet();
        }
    }

    private static final Object SYNC_LOCK = new Object();
    private static final Map<Object, DelegatingLevelMap> WRAPPERS = new HashMap<>();
    private static AtomicBoolean activeGeneration = new AtomicBoolean(false);

    private ChefTradeLegacy() { }

    /**
     * Pre-installs permanent DelegatingLevelMap wrappers for all existing professions in
     * VillagerTrades.TRADES and for the Chef profession during startup, before Folia region
     * threads begin ticking villagers, so reloads never structurally mutate the underlying HashMap.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void preinstallChefWrapper() {
        synchronized (SYNC_LOCK) {
            try {
                Map tradesMap = (Map) LegacyTypes.TRADES_CLASS.getField("TRADES").get(null);
                for (Object existingKey : List.copyOf(tradesMap.keySet())) {
                    if (existingKey != null) {
                        ensureWrapperLocked(tradesMap, existingKey);
                    }
                }
                boolean keyIsResourceKey = detectResourceKeyMap(tradesMap);
                Registry professions = (Registry) BuiltInRegistries.class.getField("VILLAGER_PROFESSION").get(null);
                Object chefKey = resolveProfessionMapKey(professions, ChefRegistryCompat.CHEF_ID, keyIsResourceKey);
                if (chefKey != null) {
                    ensureWrapperLocked(tradesMap, chefKey);
                }
            } catch (ReflectiveOperationException ignored) {
                // Deferred until first syncTrades if professions or legacy TRADES are not yet ready.
            }
        }
    }

    static CompatBridge.BuiltTrade build(Item input, Item output, int maxUses, int xp, float multiplier) {
        ItemStack stack = (ItemStack) input.minecraftItem();
        ItemStack outputStack = (ItemStack) output.minecraftItem();
        ItemCost cost = buildItemCost(stack, input.count());
        return new CompatBridge.BuiltTrade(cost, cost, cost.itemStack(), outputStack);
    }

    static ItemCost buildItemCost(ItemStack stack, int count) {
        ItemCost base = new ItemCost(stack.getItem(), count);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return base;
        }
        try {
            Object predicate = expectCustomDataPredicate(data);
            for (Constructor<?> ctor : ItemCost.class.getConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 3 && params[0] == Holder.class && params[1] == int.class
                        && params[2].isInstance(predicate)) {
                    return (ItemCost) ctor.newInstance(base.item(), count, predicate);
                }
            }
            return base;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot build legacy ItemCost with CustomData predicate", error);
        }
    }

    static Object expectCustomDataPredicate(CustomData data) throws ReflectiveOperationException {
        // 1.21.5+: DataComponentExactPredicate.expect(DataComponents.CUSTOM_DATA, data)
        // 1.21.1-1.21.4: DataComponentPredicate.builder().expect(DataComponents.CUSTOM_DATA, data).build()
        Class<?> exact = EntityClassResolver.resolveOptional("net.minecraft.core.component.DataComponentExactPredicate");
        if (exact != null) {
            for (Method method : exact.getMethods()) {
                if ("expect".equals(method.getName()) && method.getParameterCount() == 2) {
                    return method.invoke(null, DataComponents.CUSTOM_DATA, data);
                }
            }
        }
        Class<?> predicateClass = Class.forName("net.minecraft.core.component.DataComponentPredicate");
        Object builder = predicateClass.getMethod("builder").invoke(null);
        for (Method method : builder.getClass().getMethods()) {
            if ("expect".equals(method.getName()) && method.getParameterCount() == 2) {
                method.invoke(builder, DataComponents.CUSTOM_DATA, data);
                break;
            }
        }
        return builder.getClass().getMethod("build").invoke(builder);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void syncTrades(List<CompatBridge.ChefTradeSpec> entries, Consumer<Object> onOfferCreated) {
        synchronized (SYNC_LOCK) {
            try {
                Map tradesMap = (Map) LegacyTypes.TRADES_CLASS.getField("TRADES").get(null);
                activeGeneration.set(false);
                AtomicBoolean generation = new AtomicBoolean(true);
                activeGeneration = generation;

                boolean keyIsResourceKey = detectResourceKeyMap(tradesMap);
                Registry professions = (Registry) BuiltInRegistries.class.getField("VILLAGER_PROFESSION").get(null);
                Map<Object, Map<Integer, List<Object>>> grouped = new LinkedHashMap<>();
                for (CompatBridge.ChefTradeSpec spec : entries) {
                    Object profKey = resolveProfessionMapKey(professions, spec.profession(), keyIsResourceKey);
                    if (profKey == null) {
                        continue;
                    }
                    Object listing = createListing(spec, onOfferCreated, generation);
                    grouped.computeIfAbsent(profKey, ignored -> new LinkedHashMap<>())
                            .computeIfAbsent(spec.level(), ignored -> new ArrayList<>())
                            .add(listing);
                }

                // Restore baseline on any previously wrapped profession no longer present in entries.
                for (Map.Entry<Object, DelegatingLevelMap> installed : WRAPPERS.entrySet()) {
                    if (!grouped.containsKey(installed.getKey())) {
                        installed.getValue().restoreBaseline();
                    }
                }

                for (Map.Entry<Object, Map<Integer, List<Object>>> entry : grouped.entrySet()) {
                    Object profKey = entry.getKey();
                    DelegatingLevelMap wrapper = ensureWrapperLocked(tradesMap, profKey);
                    Int2ObjectMap<Object> baseline = wrapper.baseline();
                    Int2ObjectOpenHashMap<Object> merged = new Int2ObjectOpenHashMap<>(baseline);
                    for (Map.Entry<Integer, List<Object>> levelEntry : entry.getValue().entrySet()) {
                        int level = levelEntry.getKey();
                        List<Object> added = levelEntry.getValue();
                        Object priorArray = merged.get(level);
                        int priorLen = priorArray == null ? 0 : Array.getLength(priorArray);
                        Object combined = Array.newInstance(LegacyTypes.LISTING_CLASS, priorLen + added.size());
                        for (int i = 0; i < priorLen; i++) {
                            Array.set(combined, i, Array.get(priorArray, i));
                        }
                        for (int i = 0; i < added.size(); i++) {
                            Array.set(combined, priorLen + i, added.get(i));
                        }
                        merged.put(level, combined);
                    }
                    wrapper.swap(merged);
                }
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot sync legacy Chef trades into VillagerTrades.TRADES", error);
            }
        }
    }

    static void clearTrades() {
        synchronized (SYNC_LOCK) {
            activeGeneration.set(false);
            for (DelegatingLevelMap wrapper : WRAPPERS.values()) {
                wrapper.restoreBaseline();
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static DelegatingLevelMap ensureWrapperLocked(Map tradesMap, Object profKey) {
        DelegatingLevelMap wrapper = WRAPPERS.get(profKey);
        if (wrapper != null) {
            return wrapper;
        }
        Object existing = tradesMap.get(profKey);
        if (existing instanceof DelegatingLevelMap alreadyInstalled) {
            WRAPPERS.put(profKey, alreadyInstalled);
            return alreadyInstalled;
        }
        Int2ObjectMap<Object> baseline = existing instanceof Int2ObjectMap map
                ? (Int2ObjectMap<Object>) map
                : Int2ObjectMaps.emptyMap();
        wrapper = new DelegatingLevelMap(baseline);
        WRAPPERS.put(profKey, wrapper);
        tradesMap.put(profKey, wrapper);
        return wrapper;
    }

    @SuppressWarnings("rawtypes")
    private static boolean detectResourceKeyMap(Map tradesMap) {
        for (Object existingKey : tradesMap.keySet()) {
            if (existingKey != null) {
                return existingKey.getClass().getName().endsWith(".ResourceKey");
            }
        }
        return false;
    }

    @SuppressWarnings("rawtypes")
    private static Object resolveProfessionMapKey(Registry professions, String id, boolean resourceKey) {
        Optional<?> holderOpt = RegistryCompat.getHolder(professions, IdentifierCompat.parse(id));
        if (holderOpt.isEmpty() && id.startsWith("kaleidoscope_cookery:")) {
            holderOpt = RegistryCompat.getHolder(professions,
                    IdentifierCompat.parse(id.replace("kaleidoscope_cookery:", "kaleidoscopecookery:")));
        }
        if (holderOpt.isEmpty()) {
            return null;
        }
        Holder<?> holder = (Holder<?>) holderOpt.get();
        return resourceKey ? holder.unwrapKey().orElse(null) : holder.value();
    }

    private static Object createListing(CompatBridge.ChefTradeSpec spec, Consumer<Object> onOfferCreated, AtomicBoolean generation) {
        return Proxy.newProxyInstance(
                LegacyTypes.LISTING_CLASS.getClassLoader(),
                new Class<?>[] {LegacyTypes.LISTING_CLASS},
                (proxy, method, args) -> {
                    if ("getOffer".equals(method.getName()) && args != null && args.length == 2) {
                        if (!generation.get()) {
                            return null;
                        }
                        if (spec.enchanted()) {
                            Entity trader = (Entity) args[0];
                            return ChefEquipmentTradeCompat.createLegacy(
                                    trader.level().registryAccess(),
                                    args[1],
                                    spec.resultStack(),
                                    spec.inputCount(),
                                    spec.maxUses(),
                                    spec.xp(),
                                    spec.multiplier());
                        }
                        ItemCost cost = (ItemCost) spec.trade();
                        ItemStack output = ((ItemStack) spec.resultStack()).copy();
                        MerchantOffer offer = new MerchantOffer(
                                cost, Optional.empty(), output, spec.maxUses(), spec.xp(), spec.multiplier());
                        onOfferCreated.accept(new Object[] {offer, spec});
                        return offer;
                    }
                    if ("toString".equals(method.getName())) {
                        return "ChefTradeListing[" + spec.id() + "]";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    return null;
                });
    }
}
