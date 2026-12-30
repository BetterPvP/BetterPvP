package me.mykindos.betterpvp.core.world.generator;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@DisplayName("An empty world")
class PlatformWorldGeneratorTest {

    private final PlatformWorldGenerator generator = new PlatformWorldGenerator();

    @Test
    @DisplayName("has a floor right under its spawn point")
    void spawnStandsOnThePlatform() {
        final Location spawn = generator.getFixedSpawnLocation(mock(World.class), new Random());
        final int floor = spawn.getBlockY() - 1;

        verify(generate(spawn.getBlockX() >> 4, spawn.getBlockZ() >> 4))
                .setRegion(0, floor, 0, 16, floor + 1, 16, Material.STONE);
        assertEquals(0, spawn.getX());
        assertEquals(0, spawn.getZ());
    }

    @Test
    @DisplayName("has nothing beyond the platform")
    void nothingBeyondThePlatform() {
        verifyNoInteractions(generate(1, 0), generate(0, 1), generate(-2, 0), generate(0, -2));
    }

    private ChunkGenerator.ChunkData generate(int chunkX, int chunkZ) {
        final ChunkGenerator.ChunkData chunk = mock(ChunkGenerator.ChunkData.class);
        generator.generateSurface(mock(WorldInfo.class), new Random(), chunkX, chunkZ, chunk);
        return chunk;
    }
}
