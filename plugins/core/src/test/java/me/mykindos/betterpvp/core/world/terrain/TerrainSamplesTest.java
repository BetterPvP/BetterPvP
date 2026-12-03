package me.mykindos.betterpvp.core.world.terrain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Terrain samples keep each column of a rectangle by world coordinates")
class TerrainSamplesTest {

    private final TerrainSamples samples = new TerrainSamples(-2, 3, 1, 5);

    @Test
    @DisplayName("the rectangle includes both corners")
    void size() {
        assertEquals(-2, samples.minX());
        assertEquals(3, samples.minZ());
        assertEquals(4, samples.width());
        assertEquals(3, samples.depth());
    }

    @Test
    @DisplayName("a recorded column reads back by its index, and maps back to its world coordinates")
    void recordsAColumn() {
        samples.record(0, 4, 71, true, false);
        samples.record(1, 5, 64, false, true);

        final int i = samples.index(2, 1);
        assertEquals(71, samples.height(i));
        assertTrue(samples.water(i));
        assertFalse(samples.beachMaterial(i));
        assertEquals(0, samples.worldX(i));
        assertEquals(4, samples.worldZ(i));

        final int corner = samples.index(3, 2);
        assertEquals(64, samples.height(corner));
        assertTrue(samples.beachMaterial(corner));
    }

    @Test
    @DisplayName("a column outside the rectangle has no index, and recording it changes nothing")
    void outside() {
        assertEquals(-1, samples.index(-1, 0));
        assertEquals(-1, samples.index(0, 3));
        assertEquals(-1, samples.index(4, 0));

        samples.record(2, 3, 99, true, true);
        samples.record(-2, 6, 99, true, true);
        for (int i = 0; i < samples.width() * samples.depth(); i++) {
            assertEquals(0, samples.height(i));
        }
    }

    @Test
    @DisplayName("neighbours step one column each way, and none lies off the edge")
    void neighbours() {
        final int middle = samples.index(1, 1);
        assertEquals(samples.index(1, 0), samples.neighbour(middle, TerrainSamples.Direction.NORTH));
        assertEquals(samples.index(1, 2), samples.neighbour(middle, TerrainSamples.Direction.SOUTH));
        assertEquals(samples.index(2, 1), samples.neighbour(middle, TerrainSamples.Direction.EAST));
        assertEquals(samples.index(0, 1), samples.neighbour(middle, TerrainSamples.Direction.WEST));

        final int corner = samples.index(0, 0);
        assertEquals(-1, samples.neighbour(corner, TerrainSamples.Direction.NORTH));
        assertEquals(-1, samples.neighbour(corner, TerrainSamples.Direction.WEST));
        assertEquals(-1, samples.neighbour(samples.index(3, 2), TerrainSamples.Direction.EAST));
    }
}
