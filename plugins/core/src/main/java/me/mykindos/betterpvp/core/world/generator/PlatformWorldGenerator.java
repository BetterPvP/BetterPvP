package me.mykindos.betterpvp.core.world.generator;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

/**
 * Generates a world with nothing in it but a stone platform, two chunks wide, with the spawn point in its middle. The
 * void biome keeps mobs from spawning.
 */
public class PlatformWorldGenerator extends ChunkGenerator {

    private static final int FLOOR = 64;

    @Override
    public void generateSurface(@NotNull WorldInfo world, @NotNull Random random, int chunkX, int chunkZ,
                                @NotNull ChunkData chunk) {
        if (chunkX >= -1 && chunkX <= 0 && chunkZ >= -1 && chunkZ <= 0) {
            chunk.setRegion(0, FLOOR, 0, 16, FLOOR + 1, 16, Material.STONE);
        }
    }

    @Override
    public @NotNull Location getFixedSpawnLocation(@NotNull World world, @NotNull Random random) {
        return new Location(world, 0, FLOOR + 1, 0);
    }

    @Override
    public @NotNull BiomeProvider getDefaultBiomeProvider(@NotNull WorldInfo world) {
        return new BiomeProvider() {
            @Override
            public @NotNull Biome getBiome(@NotNull WorldInfo info, int x, int y, int z) {
                return Biome.THE_VOID;
            }

            @Override
            public @NotNull List<Biome> getBiomes(@NotNull WorldInfo info) {
                return List.of(Biome.THE_VOID);
            }
        };
    }
}
