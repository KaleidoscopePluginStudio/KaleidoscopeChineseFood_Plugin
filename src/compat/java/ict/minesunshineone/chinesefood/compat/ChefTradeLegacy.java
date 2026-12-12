package ict.minesunshineone.chinesefood.compat;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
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
 * MC 1.21.1-26.2 Chef trade adapter: merges VillagerTrades.ItemListing arrays into
 * VillagerTrades.TRADES keyed by VillagerProfession (1.21.1-1.21.4) or
 * ResourceKey&lt;VillagerProfession&gt; (1.21.5-26.2), preserving vanilla trades and cleaning up on reload/disable.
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

    private static final Object SYNC_LOCK = new Object();
    private static final Map<Object, Set<Object>> OWNED_LISTINGS = new HashMap<>();
    private static AtomicBoolean activeGeneration = new AtomicBoolean(false);

    private ChefTradeLegacy() { }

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
                // Retire previous generation's dynamic proxies and strip them without losing vanilla listings.
                stripOwnedLocked(tradesMap);

                AtomicBoolean generation = new AtomicBoolean(true);
                activeGeneration = generation;

                boolean keyIsResourceKey = false;
                for (Object existingKey : tradesMap.keySet()) {
                    if (existingKey != null && existingKey.getClass().getName().endsWith(".ResourceKey")) {
                        keyIsResourceKey = true;
                    }
                    break;
                }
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
                for (Map.Entry<Object, Map<Integer, List<Object>>> entry : grouped.entrySet()) {
                    Object profKey = entry.getKey();
                    Int2ObjectMap<Object> existing = (Int2ObjectMap<Object>) tradesMap.get(profKey);
                    Int2ObjectMap<Object> merged = existing == null
                            ? new Int2ObjectOpenHashMap<>()
                            : new Int2ObjectOpenHashMap<>(existing);
                    Set<Object> owned = OWNED_LISTINGS.computeIfAbsent(
                            profKey, ignored -> Collections.newSetFromMap(new IdentityHashMap<>()));
                    for (Map.Entry<Integer, List<Object>> levelEntry : entry.getValue().entrySet()) {
                        int level = levelEntry.getKey();
                        List<Object> added = levelEntry.getValue();
                        owned.addAll(added);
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
                    tradesMap.put(profKey, merged);
                }
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot sync legacy Chef trades into VillagerTrades.TRADES", error);
            }
        }
    }

    @SuppressWarnings({"rawtypes"})
    static void clearTrades() {
        synchronized (SYNC_LOCK) {
            activeGeneration.set(false);
            if (OWNED_LISTINGS.isEmpty()) {
                return;
            }
            try {
                Map tradesMap = (Map) LegacyTypes.TRADES_CLASS.getField("TRADES").get(null);
                stripOwnedLocked(tradesMap);
            } catch (ReflectiveOperationException error) {
                OWNED_LISTINGS.clear();
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void stripOwnedLocked(Map tradesMap) {
        activeGeneration.set(false);
        for (Map.Entry<Object, Set<Object>> ownedEntry : OWNED_LISTINGS.entrySet()) {
            Object profKey = ownedEntry.getKey();
            Set<Object> owned = ownedEntry.getValue();
            if (owned.isEmpty()) {
                continue;
            }
            Object rawLevels = tradesMap.get(profKey);
            if (!(rawLevels instanceof Int2ObjectMap existing)) {
                continue;
            }
            Int2ObjectMap<Object> cleaned = new Int2ObjectOpenHashMap<>();
            for (Object entryObj : existing.int2ObjectEntrySet()) {
                Int2ObjectMap.Entry<?> levelEntry = (Int2ObjectMap.Entry<?>) entryObj;
                int level = levelEntry.getIntKey();
                Object array = levelEntry.getValue();
                if (array == null) {
                    continue;
                }
                int len = Array.getLength(array);
                List<Object> kept = new ArrayList<>(len);
                for (int i = 0; i < len; i++) {
                    Object item = Array.get(array, i);
                    if (!owned.contains(item)) {
                        kept.add(item);
                    }
                }
                if (!kept.isEmpty()) {
                    Object nextArray = Array.newInstance(LegacyTypes.LISTING_CLASS, kept.size());
                    for (int i = 0; i < kept.size(); i++) {
                        Array.set(nextArray, i, kept.get(i));
                    }
                    cleaned.put(level, nextArray);
                }
            }
            if (cleaned.isEmpty()) {
                tradesMap.remove(profKey);
            } else {
                tradesMap.put(profKey, cleaned);
            }
        }
        OWNED_LISTINGS.clear();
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
