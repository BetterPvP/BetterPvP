package me.mykindos.betterpvp.core.world.zone;

import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.PolygonRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Region bounds follow their Mapper region, with a footprint and chunks worked out once")
class RegionBoundsTest {

    private final World world = mock(World.class);
    private final World otherWorld = mock(World.class);

    @BeforeEach
    void setUp() {
        // Mapper's regions log through Bukkit, so a server has to exist
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a cuboid contains what its region contains, only in its own world")
    void cuboidContains() {
        final RegionBounds bounds = RegionBounds.of(cuboid(0, 60, 0, 20, 80, 40));

        assertTrue(bounds.contains(at(world, 10, 70, 10)));
        assertFalse(bounds.contains(at(world, 10, 90, 10)));
        assertFalse(bounds.contains(at(world, 30, 70, 10)));
        assertFalse(bounds.contains(at(otherWorld, 10, 70, 10)));
        assertSame(world, bounds.getWorld());
    }

    @Test
    @DisplayName("a cuboid covers every column of its footprint at any height, and the chunks under it")
    void cuboidColumnsAndChunks() {
        final RegionBounds bounds = RegionBounds.of(cuboid(0, 60, 0, 20, 80, 40));

        assertTrue(bounds.containsColumn(world, 5, 200, 5));
        assertTrue(bounds.containsColumn(world, 20, -64, 40));
        assertFalse(bounds.containsColumn(world, 21, 70, 5));
        assertFalse(bounds.containsColumn(otherWorld, 5, 70, 5));
        assertEquals(Set.of(Chunk.getChunkKey(0, 0), Chunk.getChunkKey(0, 1), Chunk.getChunkKey(0, 2),
                Chunk.getChunkKey(1, 0), Chunk.getChunkKey(1, 1), Chunk.getChunkKey(1, 2)), bounds.coveredChunks());
    }

    @Test
    @DisplayName("a polygon covers the footprints and chunks of all its boxes, and nothing between them")
    void polygon() {
        final PolygonRegion polygon = new PolygonRegion("zone", List.of(
                cuboid(0, 60, 0, 5, 80, 5),
                cuboid(-20, 60, 30, -17, 80, 33)));
        final RegionBounds bounds = RegionBounds.of(polygon);

        assertTrue(bounds.containsColumn(world, 3, 0, 3));
        assertTrue(bounds.containsColumn(world, -18, 0, 31));
        assertFalse(bounds.containsColumn(world, -8, 0, 15));
        assertEquals(Set.of(Chunk.getChunkKey(0, 0), Chunk.getChunkKey(-2, 1), Chunk.getChunkKey(-2, 2)),
                bounds.coveredChunks());
    }

    @Test
    @DisplayName("a point covers its own column and chunk")
    void point() {
        final RegionBounds bounds = RegionBounds.of(new PointRegion("spot", at(world, -3, 64, 17)));

        assertTrue(bounds.containsColumn(world, -3, 100, 17));
        assertFalse(bounds.containsColumn(world, -2, 64, 17));
        assertEquals(Set.of(Chunk.getChunkKey(-1, 1)), bounds.coveredChunks());
    }

    @Test
    @DisplayName("a shape without a known footprint covers no chunks and answers columns at the height given")
    void unknownShape() {
        final Region region = mock(Region.class);
        when(region.getWorld()).thenReturn(world);
        when(region.contains(any())).thenAnswer(invocation -> invocation.<Location>getArgument(0).getY() > 50);
        final RegionBounds bounds = RegionBounds.of(region);

        assertTrue(bounds.coveredChunks().isEmpty());
        assertTrue(bounds.containsColumn(world, 0, 60, 0));
        assertFalse(bounds.containsColumn(world, 0, 40, 0));
        assertSame(region, bounds.getRegion());
    }

    @Test
    @DisplayName("a region not yet in a world contains nothing")
    void noWorld() {
        final Region region = mock(Region.class);
        when(region.contains(any())).thenReturn(true);

        assertFalse(RegionBounds.of(region).contains(at(world, 0, 0, 0)));
    }

    private CuboidRegion cuboid(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new CuboidRegion("zone", at(world, minX, minY, minZ), at(world, maxX, maxY, maxZ));
    }

    private static Location at(World in, double x, double y, double z) {
        return new Location(in, x, y, z);
    }
}
