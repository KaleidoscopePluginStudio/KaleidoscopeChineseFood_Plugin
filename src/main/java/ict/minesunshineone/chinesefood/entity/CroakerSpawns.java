package ict.minesunshineone.chinesefood.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Adds a distinct weighted candidate without changing vanilla pools or global registries. */
public final class CroakerSpawns implements AutoCloseable {
    private static final Identifier[] OCEANS = {
            Identifier.parse("minecraft:ocean"),
            Identifier.parse("minecraft:cold_ocean"),
            Identifier.parse("minecraft:lukewarm_ocean")
    };
    private final MobSpawnSettings.SpawnerData entry;
    private final Weighted<MobSpawnSettings.SpawnerData> weighted;
    private final Map<WeightedList<MobSpawnSettings.SpawnerData>, WeightedList<MobSpawnSettings.SpawnerData>> pools = new WeakHashMap<>();
    private final ThreadLocal<boolean[]> selected = new ThreadLocal<>();
    private final CroakerSpawnHooks hooks;
    private volatile boolean closed;
    public final Function<Object[], Object> poolCallback = this::pool;
    public final Supplier<AutoCloseable> scopeCallback = this::scope;
    public final Consumer<Object> selectCallback = this::select;
    public final Consumer<Object> createCallback = this::created;
    public final Predicate<Object[]> membershipCallback = this::member;

    public CroakerSpawns(JavaPlugin plugin) {
        this.entry = new MobSpawnSettings.SpawnerData(EntityTypes.COD, UniformInt.of(3, 6));
        this.weighted = new Weighted<>(this.entry, 10);
        this.hooks = new CroakerSpawnHooks(plugin.getName());
    }

    public boolean active() { return !closed; }

    private void select(Object value) {
        boolean[] state = selected.get();
        if (state != null) {
            state[0] = value == entry;
        }
    }

    private boolean member(Object[] args) {
        return args[0] != entry || ocean((Level) args[1], (BlockPos) args[2]);
    }

    @SuppressWarnings("unchecked")
    private Object pool(Object[] args) {
        WeightedList<MobSpawnSettings.SpawnerData> original = (WeightedList<MobSpawnSettings.SpawnerData>) args[2];
        if (closed || !ocean((Level) args[0], (BlockPos) args[1])) {
            return original;
        }
        synchronized (pools) {
            WeightedList<MobSpawnSettings.SpawnerData> cached = pools.get(original);
            if (cached != null) {
                return cached;
            }
            List<Weighted<MobSpawnSettings.SpawnerData>> entries = new ArrayList<>(original.unwrap());
            for (Weighted<MobSpawnSettings.SpawnerData> value : entries) {
                if (value == weighted) {
                    return original;
                }
            }
            entries.add(weighted);
            WeightedList<MobSpawnSettings.SpawnerData> result = WeightedList.of(entries);
            pools.put(original, result);
            return result;
        }
    }

    private boolean ocean(Level level, BlockPos pos) {
        Holder<Biome> holder = level.getBiome(pos);
        for (Identifier id : OCEANS) {
            if (holder.is(id)) {
                return true;
            }
        }
        return false;
    }

    private AutoCloseable scope() {
        boolean[] previous = selected.get();
        selected.set(new boolean[1]);
        return () -> {
            if (previous == null) {
                selected.remove();
            } else {
                selected.set(previous);
            }
        };
    }

    private void created(Object raw) {
        boolean[] state = selected.get();
        if (closed || state == null || !state[0] || !(raw instanceof Cod cod)) {
            return;
        }
        state[0] = false;
        cod.getBukkitEntity().getPersistentDataContainer().set(YellowCroakers.MARK, PersistentDataType.INTEGER, 1);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        selected.remove();
        synchronized (pools) {
            pools.clear();
        }
        hooks.close();
    }
}
