package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import org.bukkit.Bukkit;
import org.bukkit.World;

/** Repairs missing stove records without invalidating sections or resetting existing POI tickets. */
final class ChefPoiIndex {
    // MC 26.3 returns PoiRecord whereas 1.21.1-26.2 returns void; adapt via MethodHandle to avoid NoSuchMethodError.
    private static final MethodHandle POI_ADD = resolvePoiAdd();

    private static MethodHandle resolvePoiAdd() {
        try {
            Method method = PoiManager.class.getMethod("add", BlockPos.class, Holder.class);
            return MethodHandles.publicLookup().unreflect(method)
                    .asType(MethodType.methodType(void.class, PoiManager.class, BlockPos.class, Holder.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    int repair(World world, int x, int z, Set<Object> stoves) {
        if (stoves.isEmpty() || !Bukkit.isOwnedByCurrentRegion(world, x, z) || !world.isChunkLoaded(x, z)) {
            return 0;
        }
        ServerLevel level = (ServerLevel) BukkitAdaptor.adapt(world).minecraftWorld();
        PoiManager poi = level.getPoiManager();
        LevelChunkSection[] sections = level.getChunk(x, z).getSections();
        Predicate<BlockState> wanted = stoves::contains;
        int repaired = 0;
        int minY = world.getMinHeight();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(wanted)) {
                continue;
            }
            // Nearby cells commonly share the exact same immutable state. Memoize runs, not positions.
            BlockState previous = null;
            boolean isStove = false;
            for (int dy = 0; dy < 16; dy++) {
                for (int dz = 0; dz < 16; dz++) {
                    for (int dx = 0; dx < 16; dx++) {
                        BlockState state = section.getBlockState(dx, dy, dz);
                        if (state != previous) {
                            previous = state;
                            isStove = !state.isAir() && stoves.contains(state);
                        }
                        if (!isStove) continue;
                        BlockPos pos = new BlockPos((x << 4) + dx, minY + (i << 4) + dy, (z << 4) + dz);
                        if (poi.getType(pos).isEmpty()) {
                            try {
                                POI_ADD.invokeExact(poi, pos, (Holder<?>) ChefRegistryCompat.stoveHolder());
                            } catch (Throwable error) {
                                throw new IllegalStateException("Cannot add stove POI record", error);
                            }
                            repaired++;
                        }
                    }
                }
            }
        }
        return repaired;
    }
}
