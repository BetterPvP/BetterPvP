package me.mykindos.betterpvp.datapoints;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class RegionTest {

    private final World world = mock(World.class);

    private Location at(double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    @Test
    void aBoxSortsItsCornersAndHoldsTheirBlocks() {
        final CuboidRegion box = new CuboidRegion("mine", at(5, 60, -3), at(-2, 64, 9));

        assertEquals(at(-2, 60, -3), box.getMin());
        assertEquals(at(5, 64, 9), box.getMax());
        assertTrue(box.contains(at(5.9, 64.9, 9.9)));
        assertFalse(box.contains(at(6, 64, 9)));
        assertFalse(box.contains(new Location(mock(World.class), 0, 62, 0)));
        assertThrows(IllegalArgumentException.class, () -> new CuboidRegion("mine", at(0, 0, 0), new Location(null, 1, 1, 1)));
    }

    @Test
    void aPolygonHoldsWhatItsBoxesHold() {
        final RegionOptions options = RegionOptions.builder().color(RegionColor.GREEN).build();
        final PolygonRegion polygon = new PolygonRegion("spawn", List.of(new CuboidRegion("a", at(0, 0, 0), at(1, 1, 1)),
                new CuboidRegion("b", at(10, 0, 0), at(11, 1, 1))), options);

        assertTrue(polygon.contains(at(0, 0, 0)));
        assertTrue(polygon.contains(at(11, 1, 1)));
        assertFalse(polygon.contains(at(5, 0, 0)));
        assertTrue(polygon.getChildren().stream().allMatch(child -> child.getOptions().equals(options)));
        assertThrows(IllegalArgumentException.class, () -> new PolygonRegion("spawn", List.of()));
        final CuboidRegion elsewhere = new CuboidRegion("c", new Location(null, 0, 0, 0), new Location(null, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PolygonRegion("spawn", List.of(polygon.getChildren().getFirst(), elsewhere)));
    }

    @Test
    void aPathHoldsWhatIsNearItsPoints() {
        final PathRegion path = new PathRegion("npc_route", List.of(at(0, 0, 0), at(8, 0, 0)));

        assertTrue(path.contains(at(8.4, 0, 0)));
        assertFalse(path.contains(at(4, 0, 0)));
        assertFalse(path.contains(new Location(null, 8, 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> new PathRegion("npc_route", List.of()));
    }

    @Test
    void aPerspectiveTakesTheDirectionOfItsPlace() {
        final Location facing = new Location(world, 1, 2, 3, 90, 45);
        final PerspectiveRegion perspective = new PerspectiveRegion("npc_resident", facing);

        assertEquals(90, perspective.getYaw());
        assertEquals(facing, perspective.getLocation());
        assertTrue(perspective.contains(facing));
        assertFalse(perspective.contains(at(1, 2, 3)));
        assertTrue(new PointRegion("label", facing).contains(at(1, 2, 3)));
    }

    @Test
    void everyShapeMovesToAWorldAndCannotBeChangedFromOutside() {
        final World castle = mock(World.class);
        final CuboidRegion box = new CuboidRegion("a", at(0, 0, 0), at(1, 1, 1));
        final PointRegion point = new PointRegion("b", at(0, 0, 0));
        point.getLocation().setX(9);
        assertEquals(at(0, 0, 0), point.getLocation());

        for (Region region : List.of(point, new PerspectiveRegion("c", at(0, 0, 0)), box, new PolygonRegion("d", List.of(box)),
                new PathRegion("e", List.of(at(0, 0, 0))))) {
            region.setWorld(castle);
            region.setName("renamed");

            assertSame(castle, region.getWorld());
            assertEquals("renamed", region.getName());
        }
    }
}
