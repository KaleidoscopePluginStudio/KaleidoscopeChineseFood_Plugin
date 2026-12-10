package ict.minesunshineone.chinesefood.compat;

import com.google.common.collect.ImmutableSet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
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
import net.momirealms.craftengine.core.util.VersionHelper;

/**
 * Multi-version (1.21.1-26.3) Chef VillagerProfession and Stove PoiType bootstrap registry.
 * Handles 3-tier VillagerProfession constructors:
 * - 1.21.1-1.21.4: (String, Predicate, Predicate, ImmutableSet, ImmutableSet, SoundEvent)
 * - 1.21.5-26.2:   (Component, Predicate, Predicate, ImmutableSet, ImmutableSet, SoundEvent)
 * - 26.3+:         (Component, Predicate, Predicate, ImmutableSet, ImmutableSet, SoundEvent, Int2ObjectMap)
 */
public final class ChefRegistryCompat {
    public static final String CHEF_ID = "kaleidoscope_cookery:chef";
    public static final String STOVE_ID = "kaleidoscope_cookery:stove";
    public static final String NAME = "entity.kaleidoscope_chinesefood.source_chef";

    private static volatile Holder<?> chefHolder;
    private static volatile Object chefValue;
    private static volatile Holder<PoiType> stoveHolder;
    private static volatile boolean ownsChef;

    private ChefRegistryCompat() { }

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
        boolean prior = frozen.getBoolean(registry);
        frozen.setBoolean(registry, false);
        try {
            Method registerForHolder = Registry.class.getMethod("registerForHolder",
                    Registry.class, IdentifierCompat.nativeClass(), Object.class);
            Holder.Reference<T> holder = (Holder.Reference<T>) registerForHolder.invoke(
                    null, registry, IdentifierCompat.parse(name), value);
            Method bind = Holder.Reference.class.getDeclaredMethod("bindValue", Object.class);
            bind.setAccessible(true);
            bind.invoke(holder, value);
            return holder;
        } finally {
            frozen.setBoolean(registry, prior);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static synchronized void install() {
        try {
            Registry<PoiType> pois = BuiltInRegistries.POINT_OF_INTEREST_TYPE;
            Registry professions = (Registry) BuiltInRegistries.class.getField("VILLAGER_PROFESSION").get(null);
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
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot register source Chef profession/stove before world loading", error);
        }
    }

    private static Object constructProfession(Object butcher, Predicate<Holder<PoiType>> job) throws ReflectiveOperationException {
        Class<?> profClass = EntityClassResolver.villagerProfession();
        SoundEvent workSound = (SoundEvent) profClass.getMethod("workSound").invoke(butcher);
        if (VersionHelper.isOrAbove26_3) {
            Object tradeSets = profClass.getMethod("tradeSetsByLevel").invoke(butcher);
            for (Constructor<?> ctor : profClass.getDeclaredConstructors()) {
                if (ctor.getParameterCount() == 7) {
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
            Registry professions = (Registry) BuiltInRegistries.class.getField("VILLAGER_PROFESSION").get(null);
            chefHolder = find(professions, CHEF_ID);
            stoveHolder = find(BuiltInRegistries.POINT_OF_INTEREST_TYPE, STOVE_ID);
            if (chefHolder == null || stoveHolder == null) {
                install();
                return;
            }
            chefValue = chefHolder.value();
            ownsChef = readProfessionName(chefValue).contains(NAME);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot load Chef registry entries", error);
        }
    }
}
