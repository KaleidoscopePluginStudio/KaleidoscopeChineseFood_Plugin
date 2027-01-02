package ict.minesunshineone.chinesefood.compat;

import com.google.common.collect.ImmutableSet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.IdentifierCompat;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Villager;

/**
 * Multi-version (1.21.1-26.3) Chef VillagerProfession and Stove PoiType bootstrap registry.
 * Handles 3-tier VillagerProfession constructors dynamically:
 * - 1.21.1-1.21.4:  (String, Predicate, Predicate, ImmutableSet, ImmutableSet, SoundEvent)
 * - 1.21.5-1.21.11: (Component, Predicate, Predicate, ImmutableSet, ImmutableSet, SoundEvent)
 * - 26.1+:          (Component, Predicate, Predicate, ImmutableSet, ImmutableSet, SoundEvent, Int2ObjectMap)
 */
public final class ChefRegistryCompat {
    public static final String CHEF_ID = "kaleidoscope_cookery:chef";
    public static final String STOVE_ID = "kaleidoscope_cookery:stove";
    public static final String NAME = "entity.kaleidoscope_chinesefood.source_chef";

    private static volatile Holder<?> chefHolder;
    private static volatile Object chefValue;
    private static volatile Holder<PoiType> stoveHolder;
    private static volatile boolean ownsChef;
    private static final Registry<?> VILLAGER_PROFESSION_REGISTRY = resolveVillagerProfessionsRegistry();

    private ChefRegistryCompat() { }

    private static Registry<?> resolveVillagerProfessionsRegistry() {
        try {
            return (Registry<?>) BuiltInRegistries.class.getField("VILLAGER_PROFESSION").get(null);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    @SuppressWarnings("rawtypes")
    static Registry villagerProfessionsRegistry() {
        return VILLAGER_PROFESSION_REGISTRY;
    }

    static boolean isChefProfession(Villager villager) {
        if (villager == null) {
            return false;
        }
        String key = villager.getProfession().getKey().toString();
        return CHEF_ID.equals(key) || "kaleidoscopecookery:chef".equals(key);
    }

    public static Holder<?> chefHolder() {
        return chefHolder;
    }

    public static Object chefValue() {
        return chefValue;
    }

    public static Holder<PoiType> stoveHolder() {
        return stoveHolder;
    }

    public static boolean ownsChef() {
        return ownsChef;
    }

    @SuppressWarnings("unchecked")
    private static <T> Holder<T> find(Registry<T> registry, String id) {
        Object nativeId = IdentifierCompat.parse(id);
        Optional<?> holder = RegistryCompat.getHolder(registry, nativeId);
        return holder.isPresent() ? (Holder<T>) holder.get() : null;
    }

    @SuppressWarnings("unchecked")
    private static <T> Holder.Reference<T> register(Registry<T> registry, String name, T value) throws ReflectiveOperationException {
        Field frozen = MappedRegistry.class.getDeclaredField("frozen");
        frozen.setAccessible(true);
        Field intrusive = MappedRegistry.class.getDeclaredField("unregisteredIntrusiveHolders");
        intrusive.setAccessible(true);
        Field temporary = RegistryCompat.temporaryUnfrozenMapField();
        Method registerForHolder = Registry.class.getMethod("registerForHolder",
                Registry.class, IdentifierCompat.nativeClass(), Object.class);
        Method bindValue = Holder.Reference.class.getDeclaredMethod("bindValue", Object.class);
        bindValue.setAccessible(true);
        Method bindTags = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bindTags.setAccessible(true);

        synchronized (registry) {
            boolean priorFrozen = frozen.getBoolean(registry);
            Object priorIntrusive = intrusive.get(registry);
            Map<Object, Object> temp = temporary == null ? null : (Map<Object, Object>) temporary.get(registry);
            Map<Object, Object> previousTemp = temp == null ? null : new HashMap<>(temp);
            frozen.setBoolean(registry, false);
            intrusive.set(registry, null);
            try {
                Holder.Reference<T> holder = (Holder.Reference<T>) registerForHolder.invoke(
                        null, registry, IdentifierCompat.parse(name), value);
                bindValue.invoke(holder, value);
                bindTags.invoke(holder, List.of());
                return holder;
            } finally {
                intrusive.set(registry, priorIntrusive);
                frozen.setBoolean(registry, priorFrozen);
                if (temp != null && previousTemp != null) {
                    temp.clear();
                    temp.putAll(previousTemp);
                }
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static synchronized void install() {
        try {
            Registry<PoiType> pois = BuiltInRegistries.POINT_OF_INTEREST_TYPE;
            Registry professions = villagerProfessionsRegistry();
            stoveHolder = find(pois, STOVE_ID);
            if (stoveHolder == null) {
                stoveHolder = register(pois, STOVE_ID, new PoiType(Set.of(), 1, 1));
            }
            chefHolder = find(professions, CHEF_ID);
            if (chefHolder == null) {
                Holder<?> butcherHolder = Objects.requireNonNull(find(professions, "minecraft:butcher"));
                Object butcher = butcherHolder.value();
                Method createKey = ResourceKey.class.getMethod("create", ResourceKey.class, IdentifierCompat.nativeClass());
                ResourceKey<PoiType> key = (ResourceKey<PoiType>) createKey.invoke(
                        null, Registries.POINT_OF_INTEREST_TYPE, IdentifierCompat.parse(STOVE_ID));
                Predicate<Holder<PoiType>> job = holder -> holder.is(key);
                Object chefProfession = constructProfession(butcher, job);
                chefHolder = register(professions, CHEF_ID, chefProfession);
            }
            chefValue = chefHolder.value();
            ownsChef = readProfessionName(chefValue).contains(NAME);
            syncBukkitProfession();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot register source Chef profession/stove before world loading", error);
        }
    }

    private static Object constructProfession(Object butcher, Predicate<Holder<PoiType>> job) throws ReflectiveOperationException {
        Class<?> profClass = EntityClassResolver.villagerProfession();
        SoundEvent workSound = (SoundEvent) profClass.getMethod("workSound").invoke(butcher);
        for (Constructor<?> ctor : profClass.getDeclaredConstructors()) {
            if (ctor.getParameterCount() == 7) {
                Object tradeSets = profClass.getMethod("tradeSetsByLevel").invoke(butcher);
                ctor.setAccessible(true);
                return ctor.newInstance(
                        Component.translatableWithFallback(NAME, "Chef"),
                        job,
                        job,
                        ImmutableSet.of(),
                        ImmutableSet.of(),
                        workSound,
                        tradeSets);
            }
        }
        for (Constructor<?> ctor : profClass.getDeclaredConstructors()) {
            if (ctor.getParameterCount() == 6) {
                ctor.setAccessible(true);
                Class<?> firstParam = ctor.getParameterTypes()[0];
                Object nameArg = firstParam == String.class
                        ? NAME
                        : Component.translatableWithFallback(NAME, "Chef");
                return ctor.newInstance(
                        nameArg,
                        job,
                        job,
                        ImmutableSet.of(),
                        ImmutableSet.of(),
                        workSound);
            }
        }
        throw new IllegalStateException("No compatible VillagerProfession constructor found on " + profClass.getName());
    }

    private static String readProfessionName(Object profession) throws ReflectiveOperationException {
        Method nameMethod = profession.getClass().getMethod("name");
        Object value = nameMethod.invoke(profession);
        return value == null ? "" : value.toString();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static synchronized void loadExisting() {
        try {
            Registry professions = villagerProfessionsRegistry();
            chefHolder = find(professions, CHEF_ID);
            stoveHolder = find(BuiltInRegistries.POINT_OF_INTEREST_TYPE, STOVE_ID);
            if (chefHolder == null || stoveHolder == null) {
                install();
                return;
            }
            chefValue = chefHolder.value();
            ownsChef = readProfessionName(chefValue).contains(NAME);
            syncBukkitProfession();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot load Chef registry entries", error);
        }
    }

    /**
     * Ensures Bukkit's Registry.VILLAGER_PROFESSION exposes the custom Chef profession on Paper 1.21.1
     * when registration occurred after bootstrap or when CraftRegistry / SimpleRegistry cached entries early.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void syncBukkitProfession() {
        if (chefHolder == null || chefValue == null) {
            return;
        }
        try {
            if (Bukkit.getServer() == null) {
                return;
            }
            org.bukkit.Registry<Villager.Profession> bukkitRegistry = org.bukkit.Registry.VILLAGER_PROFESSION;
            NamespacedKey key = NamespacedKey.fromString(CHEF_ID);
            if (bukkitRegistry == null || key == null) {
                return;
            }
            if (bukkitRegistry.get(key) != null) {
                return;
            }
            // Clear any cached negative entry on CraftRegistry and retry native lookup first.
            Field cacheField = findField(bukkitRegistry.getClass(), "cache");
            if (cacheField != null) {
                Object cacheObj = cacheField.get(bukkitRegistry);
                if (cacheObj instanceof Map map) {
                    map.remove(key);
                }
                if (bukkitRegistry.get(key) != null) {
                    return;
                }
            }
            // Fallback: build CraftProfession and register into CraftRegistry.cache or SimpleRegistry.map.
            Villager.Profession created = createBukkitProfession(bukkitRegistry, key, chefHolder, chefValue);
            if (created == null) {
                return;
            }
            Field targetField = cacheField != null ? cacheField : findField(bukkitRegistry.getClass(), "map");
            if (targetField != null) {
                Object rawMap = targetField.get(bukkitRegistry);
                if (rawMap instanceof Map existing) {
                    try {
                        existing.put(key, created);
                    } catch (UnsupportedOperationException immutable) {
                        Map<Object, Object> replacement = new LinkedHashMap<>(existing);
                        replacement.put(key, created);
                        targetField.set(bukkitRegistry, replacement);
                    }
                }
            }
        } catch (Throwable error) {
            Logger.getLogger(ChefRegistryCompat.class.getName()).log(
                    Level.WARNING, "Unable to sync Bukkit Registry.VILLAGER_PROFESSION for " + CHEF_ID, error);
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // walk superclass
            }
        }
        return null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Villager.Profession createBukkitProfession(
            org.bukkit.Registry<Villager.Profession> bukkitRegistry,
            NamespacedKey key,
            Holder<?> holder,
            Object nmsValue) {
        try {
            Method createBukkit = bukkitRegistry.getClass().getMethod("createBukkit", Holder.class);
            Object built = createBukkit.invoke(bukkitRegistry, holder);
            if (built instanceof Villager.Profession profession) {
                return profession;
            }
        } catch (ReflectiveOperationException ignored) {
            // try CraftRegistry mapper or CraftProfession constructors below
        }
        try {
            Field mapperField = findField(bukkitRegistry.getClass(), "minecraftToBukkit");
            if (mapperField != null) {
                Object mapper = mapperField.get(bukkitRegistry);
                if (mapper instanceof BiFunction fn) {
                    Object built = fn.apply(key, nmsValue);
                    if (built instanceof Villager.Profession profession) {
                        return profession;
                    }
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // fall through to direct CraftProfession construction
        }
        try {
            Class<?> craftProf = Class.forName("org.bukkit.craftbukkit.entity.CraftVillager$CraftProfession");
            for (Constructor<?> ctor : craftProf.getDeclaredConstructors()) {
                ctor.setAccessible(true);
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 2 && params[0] == NamespacedKey.class && params[1].isInstance(nmsValue)) {
                    return (Villager.Profession) ctor.newInstance(key, nmsValue);
                }
                if (params.length == 2 && params[0] == NamespacedKey.class && Holder.class.isAssignableFrom(params[1])) {
                    return (Villager.Profession) ctor.newInstance(key, holder);
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // unavailable on non-CraftBukkit implementation
        }
        return null;
    }
}
