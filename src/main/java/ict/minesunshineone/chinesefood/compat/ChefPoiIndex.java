package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.bootstrap.ChefRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.Set;
import java.util.function.Predicate;

/** Repairs missing stove records without invalidating sections or resetting existing POI tickets. */
final class ChefPoiIndex {
    int repair(World world, int x, int z, Set<Object> stoves) {
        if (stoves.isEmpty() || !Bukkit.isOwnedByCurrentRegion(world, x, z) || !world.isChunkLoaded(x, z)) {
            return 0;
        }
        ServerLevel level = (ServerLevel) BukkitAdaptor.adapt(world).minecraftWorld();
        PoiManager poi = level.getPoiManager();
        LevelChunkSection[] sections = level.getChunk(x, z).getSections();
        Predicate<BlockState> wanted = stoves::contains;
        int repaired = 0;
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (!section.maybeHas(wanted)) {
                continue;
            }
            for (int dy = 0; dy < 16; dy++) {
                for (int dz = 0; dz < 16; dz++) {
                    for (int dx = 0; dx < 16; dx++) {
                        if (!stoves.contains(section.getBlockState(dx, dy, dz))) {
                            continue;
                        }
                        BlockPos pos = new BlockPos((x << 4) + dx, world.getMinHeight() + (i << 4) + dy, (z << 4) + dz);
                        if (poi.getType(pos).isEmpty()) {
                            poi.add(pos, ChefRegistry.stove);
                            repaired++;
                        }
                    }
                }
            }
        }
        return repaired;
    }
}
