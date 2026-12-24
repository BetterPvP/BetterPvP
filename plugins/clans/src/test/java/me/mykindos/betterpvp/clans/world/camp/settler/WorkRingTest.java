package me.mykindos.betterpvp.clans.world.camp.settler;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WorkRingTest {

    private static final BoundingBox STRUCTURE = new BoundingBox(0, 64, 0, 9, 72, 7);

    private final World world = mock(World.class);
    private final WorkRing ring = new WorkRing(world, STRUCTURE);
    /** Columns with water instead of ground lie at this x or beyond. */
    private int shore = Integer.MAX_VALUE;

    @BeforeEach
    void setUp() {
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(invocation ->
                block(invocation.getArgument(1), invocation.<Integer>getArgument(0) < shore ? 63 : -100));
    }

    /** A block at height {@code y} of a column with solid ground at {@code floorY} only. */
    static Block block(int y, int floorY) {
        final Block block = mock(Block.class);
        when(block.isSolid()).thenReturn(y == floorY);
        when(block.isPassable()).thenReturn(y != floorY);
        when(block.getRelative(anyInt(), anyInt(), anyInt()))
                .thenAnswer(invocation -> block(y + invocation.<Integer>getArgument(1), floorY));
        return block;
    }

    private Location at(double x, double z) {
        return new Location(world, x, 64, z);
    }

    @Test
    void theWayToEverySpotStaysOutsideTheStructure() {
        final List<Location> starts = List.of(at(-20, 3), at(30, 3), at(4, -20), at(4, 30), at(-10, -10), at(20, 20));
        for (Location start : starts) {
            for (int index = 0; index < 5; index++) {
                Location previous = start;
                for (Location next : ring.way(start, index)) {
                    final Vector line = next.toVector().subtract(previous.toVector());
                    for (double part = 0; part <= 1; part += 0.01) {
                        assertFalse(STRUCTURE.contains(previous.toVector().add(line.clone().multiply(part))),
                                "from " + start.toVector() + " to spot " + index);
                    }
                    previous = next;
                }
            }
        }
    }

    @Test
    void everySpotIsTheSameFromAnywhereAndFacesTheStructure() {
        for (int index = 0; index < 5; index++) {
            final Location spot = ring.way(at(-20, 3), index).getLast();
            assertEquals(spot, ring.way(at(30, 30), index).getLast());
            assertTrue(STRUCTURE.rayTrace(spot.toVector().setY(65), spot.getDirection(), 4) != null);
        }
    }

    @Test
    void spotsAreOnlyWhereThereIsGround() {
        shore = 5;
        for (int index = 0; index < 5; index++) {
            assertTrue(ring.way(at(-20, 3), index).getLast().getX() < 5);
        }

        shore = Integer.MIN_VALUE;
        assertTrue(ring.way(at(-20, 3), 0).isEmpty());
    }
}
