package me.mykindos.betterpvp.core.world.terrain;

import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

/**
 * The terrain classifier floods the ocean in from the map edge and its seeds, grows mountains from their peaks, and
 * rings the ocean with beach. Maps here are drawn row by row: {@code ~} water, {@code .} land, {@code s} sand and
 * {@code ^} high ground. The grid starts at x 10, z -5 so world and grid coordinates differ.
 */
@DisplayName("The terrain classifier")
class TerrainClassifierTest {

    private static final int MIN_X = 10;
    private static final int MIN_Z = -5;

    private final World world = mock(World.class);
    private final TerrainClassifier classifier = new TerrainClassifier();

    @Test
    @DisplayName("water touching the edge of the map is ocean, and an enclosed pond stays interior")
    void oceanFromTheEdge() {
        final TerrainMask mask = classify(parameters(1, 1), List.of(), List.of(),
                "~~~~~~~~",
                "~......~",
                "~..~~..~",
                "~......~",
                "~~~~~~~~");

        assertSame(world, mask.getWorld());
        assertEquals(TerrainType.OCEAN, at(mask, 0, 0));
        assertEquals(TerrainType.OCEAN, at(mask, 7, 4));
        assertEquals(TerrainType.INTERIOR, at(mask, 3, 2));
        assertEquals(TerrainType.INTERIOR, at(mask, 4, 2));
    }

    @Test
    @DisplayName("a lake away from the edge becomes ocean when it holds an ocean seed")
    void seededLake() {
        final TerrainMask mask = classify(parameters(1, 1), List.of(world(3, 2)), List.of(),
                ".......",
                ".......",
                "...~~..",
                ".......",
                ".......");

        assertEquals(TerrainType.OCEAN, at(mask, 3, 2));
        assertEquals(TerrainType.OCEAN, at(mask, 4, 2));
        assertEquals(TerrainType.BEACH, at(mask, 3, 1));
        assertEquals(TerrainType.INTERIOR, at(mask, 0, 0));
    }

    @Test
    @DisplayName("seeds outside the map, or on dry land, start no ocean")
    void uselessOceanSeeds() {
        final TerrainMask mask = classify(parameters(1, 1), List.of(new int[]{500, 500}, world(1, 1)), List.of(),
                "...",
                "...",
                "...");

        assertEquals(TerrainType.INTERIOR, at(mask, 1, 1));
        assertEquals(TerrainType.INTERIOR, at(mask, 0, 0));
    }

    @Test
    @DisplayName("land within the minimum width of the ocean is beach whatever its surface")
    void guaranteedBeach() {
        final TerrainMask mask = classify(parameters(2, 4), List.of(), List.of(),
                "~.......");

        assertEquals(TerrainType.OCEAN, at(mask, 0, 0));
        assertEquals(TerrainType.BEACH, at(mask, 1, 0));
        assertEquals(TerrainType.BEACH, at(mask, 2, 0));
        assertEquals(TerrainType.INTERIOR, at(mask, 3, 0));
    }

    @Test
    @DisplayName("sand carries the beach out to the maximum width, and no further")
    void sandChasesTheBeach() {
        final TerrainMask mask = classify(parameters(2, 4), List.of(), List.of(),
                "~sssssss",
                "~ss.ssss");

        assertEquals(TerrainType.BEACH, at(mask, 3, 0));
        assertEquals(TerrainType.BEACH, at(mask, 4, 0));
        assertEquals(TerrainType.INTERIOR, at(mask, 5, 0));
        assertEquals(TerrainType.INTERIOR, at(mask, 3, 1));
        assertEquals(TerrainType.BEACH, at(mask, 4, 1));
    }

    @Test
    @DisplayName("a mountain grows from its peak over connected high ground, and a separate peak isn't part of it")
    void mountainFromItsPeak() {
        final TerrainMask mask = classify(parameters(1, 1), List.of(), List.of(world(1, 1)),
                ".....",
                ".^^.^",
                ".^...",
                ".....");

        assertEquals(TerrainType.MOUNTAIN, at(mask, 1, 1));
        assertEquals(TerrainType.MOUNTAIN, at(mask, 2, 1));
        assertEquals(TerrainType.MOUNTAIN, at(mask, 1, 2));
        assertEquals(TerrainType.INTERIOR, at(mask, 4, 1));
        assertEquals(TerrainType.INTERIOR, at(mask, 3, 1));
    }

    @Test
    @DisplayName("a mountain seed below the mountain base starts nothing, and mountain wins over beach")
    void mountainSeeds() {
        final TerrainMask low = classify(parameters(1, 1), List.of(), List.of(world(1, 0)),
                "~..");
        assertEquals(TerrainType.BEACH, at(low, 1, 0));
        assertEquals(TerrainType.INTERIOR, at(low, 2, 0));

        final TerrainMask high = classify(parameters(1, 1), List.of(), List.of(world(1, 0)),
                "~^^");
        assertEquals(TerrainType.MOUNTAIN, at(high, 1, 0));
        assertEquals(TerrainType.MOUNTAIN, at(high, 2, 0));
    }

    private TerrainMask classify(TerrainScanParameters parameters, List<int[]> oceanSeeds,
                                 List<int[]> mountainSeeds, String... rows) {
        final TerrainSamples samples = new TerrainSamples(MIN_X, MIN_Z, MIN_X + rows[0].length() - 1,
                MIN_Z + rows.length - 1);
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                final char cell = rows[row].charAt(column);
                final int height = switch (cell) {
                    case '~' -> 60;
                    case '^' -> 100;
                    default -> 70;
                };
                samples.record(MIN_X + column, MIN_Z + row, height, cell == '~', cell == 's');
            }
        }
        return classifier.classify(world, samples, parameters, oceanSeeds, mountainSeeds);
    }

    private static TerrainScanParameters parameters(int beachMinWidth, int beachMaxWidth) {
        return new TerrainScanParameters(62, beachMinWidth, beachMaxWidth, 90, Set.of());
    }

    private static int[] world(int column, int row) {
        return new int[]{MIN_X + column, MIN_Z + row};
    }

    private static TerrainType at(TerrainMask mask, int column, int row) {
        return mask.get(MIN_X + column, MIN_Z + row);
    }
}
