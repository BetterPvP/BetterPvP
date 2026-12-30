package me.mykindos.betterpvp.core.world.generator;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class VoidWorldGeneratorTest {

    @Test
    @DisplayName("a void world has a spawn point, so the server never searches for one")
    void fixedSpawn() {
        final World world = mock(World.class);

        assertEquals(new Location(world, 0.5, 1, 0.5),
                new VoidWorldGenerator().getFixedSpawnLocation(world, new Random()));
    }
}
