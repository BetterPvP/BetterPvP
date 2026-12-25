package me.mykindos.betterpvp.datapoints;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class RegionTest {

    private final World world = mock(World.class);

    private Location at(double x, double y, double z) {
        return new Location(world, x, y, z);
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
        final PointRegion point = new PointRegion("b", at(0, 0, 0));
        point.getLocation().setX(9);
        assertEquals(at(0, 0, 0), point.getLocation());

        for (Region region : List.of(point, new PerspectiveRegion("c", at(0, 0, 0)))) {
            region.setWorld(castle);
            region.setName("renamed");

            assertSame(castle, region.getWorld());
            assertEquals("renamed", region.getName());
        }
    }
}
