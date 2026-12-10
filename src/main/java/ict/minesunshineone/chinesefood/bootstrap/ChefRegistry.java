package ict.minesunshineone.chinesefood.bootstrap;

import com.google.common.collect.ImmutableSet;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Runs during datapack discovery, before worlds or client connections can use the new registry entries. */
public final class ChefRegistry {
    public static final String CHEF_ID = "kaleidoscope_cookery:chef";
    public static final String STOVE_ID = "kaleidoscope_cookery:stove";
    public static final String NAME = "entity.kaleidoscope_chinesefood.source_chef";
    public static volatile Holder<VillagerProfession> chef;
    public static volatile Holder<PoiType> stove;
    public static volatile boolean ownsChef;

    private ChefRegistry() { }

    private static <T> Holder<T> find(Registry<T> registry, String name) {
        Optional<T> found = registry.getOptional(Identifier.parse(name));
        if (found.isEmpty()) {
            return null;
        }
        ResourceKey<T> key = registry.getResourceKey(found.get()).orElseThrow();
        return registry.getOrThrow(key);
    }

    private static <T> Holder.Reference<T> register(Registry<T> registry, String name, T value) throws ReflectiveOperationException {
        Field frozen = MappedRegistry.class.getDeclaredField("frozen");
        frozen.setAccessible(true);
        boolean prior = frozen.getBoolean(registry);
        frozen.setBoolean(registry, false);
        try {
            Holder.Reference<T> holder = Registry.registerForHolder(registry, Identifier.parse(name), value);
            Method bind = Holder.Reference.class.getDeclaredMethod("bindValue", Object.class);
            bind.setAccessible(true);
            bind.invoke(holder, value);
            return holder;
        } finally {
            frozen.setBoolean(registry, prior);
        }
    }

    public static synchronized void install() {
        try {
            Registry<PoiType> pois = BuiltInRegistries.POINT_OF_INTEREST_TYPE;
            Registry<VillagerProfession> professions = BuiltInRegistries.VILLAGER_PROFESSION;
            stove = find(pois, STOVE_ID);
            if (stove == null) {
                stove = register(pois, STOVE_ID, new PoiType(Set.of(), 1, 1));
            }
            chef = find(professions, CHEF_ID);
            if (chef == null) {
                VillagerProfession butcher = Objects.requireNonNull(find(professions, "minecraft:butcher")).value();
                ResourceKey<PoiType> key = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, Identifier.parse(STOVE_ID));
                Predicate<Holder<PoiType>> job = holder -> holder.is(key);
                VillagerProfession chefProfession = new VillagerProfession(
                        Component.translatableWithFallback(NAME, "Chef"),
                        job,
                        job,
                        ImmutableSet.of(),
                        ImmutableSet.of(),
                        butcher.workSound(),
                        butcher.tradeSetsByLevel()
                );
                chef = register(professions, CHEF_ID, chefProfession);
            }
            ownsChef = chef.value().name().toString().contains(NAME);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot register source Chef profession/stove before world loading", error);
        }
    }

    public static synchronized void loadExisting() {
        chef = find(BuiltInRegistries.VILLAGER_PROFESSION, CHEF_ID);
        stove = find(BuiltInRegistries.POINT_OF_INTEREST_TYPE, STOVE_ID);
        if (chef == null || stove == null) {
            throw new IllegalStateException("Chef registry bootstrap did not run");
        }
        ownsChef = chef.value().name().toString().contains(NAME);
    }
}
