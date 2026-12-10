package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.entity.YellowCroakers;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.IdentifierCompat;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.util.VersionHelper;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Adds a distinct weighted Yellow Croaker candidate without changing vanilla pools or global registries.
 * Supports 3-tier SpawnerData / weighted pool APIs across MC 1.21.1-26.3:
 * - 26.3+:        SpawnerData(type, UniformInt) + Weighted + WeightedList
 * - 1.21.5-26.2:  SpawnerData(type, int, int)   + Weighted + WeightedList
 * - 1.21.1-1.21.4: SpawnerData(type, int, int, int) + WeightedRandomList
 */
final class CroakerSpawnsCompat implements AutoCloseable {
    private static final Object[] OCEANS = {
            IdentifierCompat.parse("minecraft:ocean"),
            IdentifierCompat.parse("minecraft:cold_ocean"),
            IdentifierCompat.parse("minecraft:lukewarm_ocean")
    };
    private static final Class<?> COD_CLASS = EntityClassResolver.cod();
    private static final MethodHandle HOLDER_IS;

    static {
        try {
            Method isMethod = Holder.class.getMethod("is", IdentifierCompat.nativeClass());
            HOLDER_IS = MethodHandles.publicLookup().unreflect(isMethod)
                    .asType(MethodType.methodType(boolean.class, Object.class, Object.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private final Object entry;
    private final Object weighted;
    private final boolean usesWeightedList;
    private final Method unwrapMethod;
    private final Method wrapPoolMethod;
    private final Map<Object, Object> pools = new WeakHashMap<>();
    private final ThreadLocal<boolean[]> selected = new ThreadLocal<>();
    private final CroakerSpawnHooksCompat hooks;
    private volatile boolean closed;

    CroakerSpawnsCompat(JavaPlugin plugin) {
        try {
            Object codType = RegistryCompat.getValue(BuiltInRegistries.ENTITY_TYPE, Key.of("minecraft:cod"));
            if (VersionHelper.isOrAbove26_3) {
                this.entry = createSpawnerData26_3(codType);
            } else if (VersionHelper.isOrAbove1_21_5) {
                this.entry = createSpawnerData1_21_5(codType);
            } else {
                this.entry = createSpawnerData1_21_1(codType);
            }
            Class<?> weightedListClass = EntityClassResolver.resolveOptional("net.minecraft.util.random.WeightedList");
            if (weightedListClass != null) {
                this.usesWeightedList = true;
                Class<?> weightedClass = Class.forName("net.minecraft.util.random.Weighted");
                Constructor<?> weightedCtor = weightedClass.getConstructor(Object.class, int.class);
                this.weighted = weightedCtor.newInstance(this.entry, 10);
                this.unwrapMethod = weightedListClass.getMethod("unwrap");
                this.wrapPoolMethod = weightedListClass.getMethod("of", List.class);
            } else {
                this.usesWeightedList = false;
                this.weighted = this.entry;
                Class<?> randomListClass = Class.forName("net.minecraft.util.random.WeightedRandomList");
                this.unwrapMethod = randomListClass.getMethod("unwrap");
                this.wrapPoolMethod = randomListClass.getMethod("create", List.class);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot initialize CroakerSpawnsCompat for this MC version", error);
        }
        this.hooks = new CroakerSpawnHooksCompat(
                () -> !this.closed && plugin.isEnabled(),
                this::pool,
                this::scope,
                this::select,
                this::created,
                this::member);
    }

    private static Object createSpawnerData26_3(Object codType) throws ReflectiveOperationException {
        for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
            if (ctor.getParameterCount() == 2) {
                return ctor.newInstance(codType, UniformInt.of(3, 6));
            }
        }
        throw new NoSuchMethodException("SpawnerData(EntityType, UniformInt)");
    }

    private static Object createSpawnerData1_21_5(Object codType) throws ReflectiveOperationException {
        for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 3 && params[1] == int.class && params[2] == int.class) {
                return ctor.newInstance(codType, 3, 6);
            }
        }
        throw new NoSuchMethodException("SpawnerData(EntityType, int, int)");
    }

    private static Object createSpawnerData1_21_1(Object codType) throws ReflectiveOperationException {
        for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 4 && params[1] == int.class && params[2] == int.class && params[3] == int.class) {
                return ctor.newInstance(codType, 10, 3, 6);
            }
        }
        // Some 1.21.x forks accept (EntityType, Weight, int, int)
        Class<?> weightClass = EntityClassResolver.resolveOptional("net.minecraft.util.random.Weight");
        if (weightClass != null) {
            Object weight = weightClass.getMethod("of", int.class).invoke(null, 10);
            for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 4 && params[1] == weightClass && params[2] == int.class && params[3] == int.class) {
                    return ctor.newInstance(codType, weight, 3, 6);
                }
            }
        }
        throw new NoSuchMethodException("SpawnerData(EntityType, weight, int, int)");
    }

    private void select(Object value) {
        boolean[] state = this.selected.get();
        if (state != null) {
            state[0] = value == this.entry;
        }
    }

    private boolean member(Object[] args) {
        return args[0] != this.entry || ocean((Level) args[1], (BlockPos) args[2]);
    }

    @SuppressWarnings("unchecked")
    private Object pool(Object[] args) {
        Object original = args[2];
        if (this.closed || original == null || !ocean((Level) args[0], (BlockPos) args[1])) {
            return original;
        }
        synchronized (this.pools) {
            Object cached = this.pools.get(original);
            if (cached != null) {
                return cached;
            }
            try {
                List<Object> entries = new ArrayList<>((List<Object>) this.unwrapMethod.invoke(original));
                for (Object value : entries) {
                    if (value == this.weighted) {
                        return original;
                    }
                }
                entries.add(this.weighted);
                Object result = this.wrapPoolMethod.invoke(null, entries);
                this.pools.put(original, result);
                return result;
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot extend croaker spawn pool (weightedList=" + this.usesWeightedList + ")", error);
            }
        }
    }

    private boolean ocean(Level level, BlockPos pos) {
        Holder<Biome> holder = level.getBiome(pos);
        try {
            for (Object id : OCEANS) {
                if ((boolean) HOLDER_IS.invokeExact((Object) holder, id)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot test ocean biome", error);
        }
    }

    private AutoCloseable scope() {
        boolean[] previous = this.selected.get();
        this.selected.set(new boolean[1]);
        return () -> {
            if (previous == null) {
                this.selected.remove();
            } else {
                this.selected.set(previous);
            }
        };
    }

    private void created(Object raw) {
        boolean[] state = this.selected.get();
        if (this.closed || state == null || !state[0] || !COD_CLASS.isInstance(raw)) {
            return;
        }
        state[0] = false;
        ((Entity) raw).getBukkitEntity().getPersistentDataContainer()
                .set(YellowCroakers.MARK, PersistentDataType.INTEGER, 1);
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.selected.remove();
        synchronized (this.pools) {
            this.pools.clear();
        }
        this.hooks.close();
    }
}
