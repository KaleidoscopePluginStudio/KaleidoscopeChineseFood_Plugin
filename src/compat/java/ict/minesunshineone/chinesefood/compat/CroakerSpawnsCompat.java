package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.entity.YellowCroakers;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Adds a distinct weighted Yellow Croaker candidate without changing vanilla pools or global registries.
 * Supports 3-tier SpawnerData / weighted pool APIs across MC 1.21.1-26.3 with zero-allocation scope tracking
 * and cached biome holder checks.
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

    /** Per-thread scope state: removes ThreadLocal entry as soon as outermost scope exits. */
    private static final class ScopeState implements AutoCloseable {
        private final ThreadLocal<ScopeState> owner;
        int depth;
        int selectedMask;

        ScopeState(ThreadLocal<ScopeState> owner) {
            this.owner = owner;
        }

        void enter() {
            if (this.depth < 32) {
                this.selectedMask &= ~(1 << this.depth);
            }
            this.depth++;
        }

        void setSelected(boolean value) {
            if (this.depth > 0 && this.depth <= 32) {
                int bit = 1 << (this.depth - 1);
                if (value) {
                    this.selectedMask |= bit;
                } else {
                    this.selectedMask &= ~bit;
                }
            }
        }

        boolean consumeSelected() {
            if (this.depth > 0 && this.depth <= 32) {
                int bit = 1 << (this.depth - 1);
                if ((this.selectedMask & bit) != 0) {
                    this.selectedMask &= ~bit;
                    return true;
                }
            }
            return false;
        }

        @Override
        public void close() {
            if (this.depth > 0) {
                this.depth--;
                if (this.depth < 32) {
                    this.selectedMask &= ~(1 << this.depth);
                }
            }
            if (this.depth == 0) {
                this.owner.remove();
            }
        }
    }

    private static final class PoolEntry extends WeakReference<Object> {
        final Object extended;

        PoolEntry(Object original, Object extended) {
            super(original);
            this.extended = extended;
        }
    }

    private static final PoolEntry[] EMPTY_POOLS = new PoolEntry[0];
    private static final int MAX_POOL_CACHE = 64;

    private final Object entry;
    private final Object weighted;
    private final boolean usesWeightedList;
    private final Method unwrapMethod;
    private final Method wrapPoolMethod;
    private final Object poolLock = new Object();
    private volatile PoolEntry[] poolCache = EMPTY_POOLS;
    private final Map<Holder<Biome>, Boolean> oceanCache = new ConcurrentHashMap<>();
    private final ThreadLocal<ScopeState> scopeState = new ThreadLocal<>();
    private final CroakerSpawnHooksCompat hooks;
    private volatile boolean closed;

    CroakerSpawnsCompat(JavaPlugin plugin) {
        try {
            Object codType = RegistryCompat.getValue(BuiltInRegistries.ENTITY_TYPE, Key.of("minecraft:cod"));
            this.entry = createSpawnerData(codType);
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

    private static Object createSpawnerData(Object codType) throws ReflectiveOperationException {
        for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
            if (ctor.getParameterCount() == 2) {
                return ctor.newInstance(codType, UniformInt.of(3, 6));
            }
        }
        for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 3 && params[1] == int.class && params[2] == int.class) {
                return ctor.newInstance(codType, 3, 6);
            }
        }
        for (Constructor<?> ctor : MobSpawnSettings.SpawnerData.class.getConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 4 && params[1] == int.class && params[2] == int.class && params[3] == int.class) {
                return ctor.newInstance(codType, 10, 3, 6);
            }
        }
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
        throw new NoSuchMethodException("No compatible MobSpawnSettings.SpawnerData constructor found");
    }

    private void select(Object value) {
        ScopeState state = this.scopeState.get();
        if (state != null) {
            state.setSelected(value == this.entry);
        }
    }

    private boolean member(Object entryArg, Object levelArg, Object posArg) {
        return entryArg != this.entry || ocean((Level) levelArg, (BlockPos) posArg);
    }

    @SuppressWarnings("unchecked")
    private Object pool(Object levelArg, Object posArg, Object original) {
        if (this.closed || original == null || !ocean((Level) levelArg, (BlockPos) posArg)) {
            return original;
        }
        PoolEntry[] snapshot = this.poolCache;
        for (PoolEntry cached : snapshot) {
            if (cached.get() == original) {
                return cached.extended;
            }
        }
        synchronized (this.poolLock) {
            if (this.closed) {
                return original;
            }
            PoolEntry[] current = this.poolCache;
            for (PoolEntry cached : current) {
                if (cached.get() == original) {
                    return cached.extended;
                }
            }
            try {
                List<Object> entries = new ArrayList<>((List<Object>) this.unwrapMethod.invoke(original));
                Object result = original;
                boolean alreadyPresent = false;
                for (Object value : entries) {
                    if (value == this.weighted) {
                        alreadyPresent = true;
                        break;
                    }
                }
                if (!alreadyPresent) {
                    entries.add(this.weighted);
                    result = this.wrapPoolMethod.invoke(null, entries);
                }
                List<PoolEntry> next = new ArrayList<>(Math.min(current.length + 1, MAX_POOL_CACHE));
                for (PoolEntry existing : current) {
                    if (existing.get() != null) {
                        next.add(existing);
                    }
                }
                if (next.size() >= MAX_POOL_CACHE) {
                    next = new ArrayList<>(next.subList(next.size() / 2, next.size()));
                }
                next.add(new PoolEntry(original, result));
                this.poolCache = next.toArray(PoolEntry[]::new);
                return result;
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot extend croaker spawn pool (weightedList=" + this.usesWeightedList + ")", error);
            }
        }
    }

    private boolean ocean(Level level, BlockPos pos) {
        Holder<Biome> holder = level.getBiome(pos);
        Boolean cached = this.oceanCache.get(holder);
        if (cached != null) {
            return cached.booleanValue();
        }
        boolean matched = checkOceanHolder(holder);
        this.oceanCache.put(holder, matched ? Boolean.TRUE : Boolean.FALSE);
        return matched;
    }

    private static boolean checkOceanHolder(Holder<Biome> holder) {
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
        ScopeState state = this.scopeState.get();
        if (state == null) {
            state = new ScopeState(this.scopeState);
            this.scopeState.set(state);
        }
        state.enter();
        return state;
    }

    private void created(Object raw) {
        if (this.closed || raw == null || raw.getClass() != COD_CLASS) {
            return;
        }
        ScopeState state = this.scopeState.get();
        if (state == null || !state.consumeSelected()) {
            return;
        }
        ((Entity) raw).getBukkitEntity().getPersistentDataContainer()
                .set(YellowCroakers.MARK, PersistentDataType.INTEGER, 1);
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.hooks.setActive(false);
        this.scopeState.remove();
        this.oceanCache.clear();
        synchronized (this.poolLock) {
            this.poolCache = EMPTY_POOLS;
        }
        this.hooks.close();
    }
}
