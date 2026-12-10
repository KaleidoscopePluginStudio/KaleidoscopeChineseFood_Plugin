package ict.minesunshineone.chinesefood.compat;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.momirealms.craftengine.proxy.minecraft.core.component.DataComponentExactPredicateProxy;

/**
 * MC 1.21.1-26.2 Chef trade adapter: injects VillagerTrades.ItemListing arrays into
 * VillagerTrades.TRADES keyed by VillagerProfession (1.21.1-1.21.4) or
 * ResourceKey&lt;VillagerProfession&gt; (1.21.5-26.2).
 */
final class ChefTradeLegacy {
    private static final Class<?> TRADES_CLASS = EntityClassResolver.resolve(
            "net.minecraft.world.entity.npc.villager.VillagerTrades",
            "net.minecraft.world.entity.npc.VillagerTrades");
    private static final Class<?> LISTING_CLASS = EntityClassResolver.resolve(
            "net.minecraft.world.entity.npc.villager.VillagerTrades$ItemListing",
            "net.minecraft.world.entity.npc.VillagerTrades$ItemListing");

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

    static Object allOfComponents(ItemStack canonical) throws ReflectiveOperationException {
        if (DataComponentExactPredicateProxy.INSTANCE != null) {
            try {
                return DataComponentExactPredicateProxy.INSTANCE.allOf(canonical.getComponents());
            } catch (Throwable ignored) {
                // Fall back to DataComponentPredicate on 1.21.1-1.21.4
            }
        }
        Class<?> predicateClass = Class.forName("net.minecraft.core.component.DataComponentPredicate");
        for (Method method : predicateClass.getMethods()) {
            if ("allOf".equals(method.getName()) && method.getParameterCount() == 1) {
                return method.invoke(null, canonical.getComponents());
            }
        }
        throw new IllegalStateException("No component predicate allOf method found");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void syncTrades(List<CompatBridge.ChefTradeSpec> entries, Consumer<Object> onOfferCreated) {
        try {
            Map tradesMap = (Map) TRADES_CLASS.getField("TRADES").get(null);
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
                Object listing = createListing(spec, onOfferCreated);
                grouped.computeIfAbsent(profKey, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(spec.level(), ignored -> new ArrayList<>())
                        .add(listing);
            }
            for (Map.Entry<Object, Map<Integer, List<Object>>> entry : grouped.entrySet()) {
                Int2ObjectMap<Object> byLevel = new Int2ObjectOpenHashMap<>();
                for (Map.Entry<Integer, List<Object>> levelEntry : entry.getValue().entrySet()) {
                    List<Object> list = levelEntry.getValue();
                    Object array = Array.newInstance(LISTING_CLASS, list.size());
                    for (int i = 0; i < list.size(); i++) {
                        Array.set(array, i, list.get(i));
                    }
                    byLevel.put(levelEntry.getKey().intValue(), array);
                }
                tradesMap.put(entry.getKey(), byLevel);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot sync legacy Chef trades into VillagerTrades.TRADES", error);
        }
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

    private static Object createListing(CompatBridge.ChefTradeSpec spec, Consumer<Object> onOfferCreated) {
        return Proxy.newProxyInstance(
                LISTING_CLASS.getClassLoader(),
                new Class<?>[] {LISTING_CLASS},
                (proxy, method, args) -> {
                    if ("getOffer".equals(method.getName()) && args != null && args.length == 2) {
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
