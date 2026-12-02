package me.mykindos.betterpvp.core.utilities;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The maths skills and world features share: distances, angles, spheres, rounding and bounded randoms.
 */
class UtilMathTest {

    private final World world = mock(World.class);

    @Test
    @DisplayName("Distances between locations are 3D or flat, and the flat one ignores height")
    void distances() {
        final Location a = new Location(world, 0, 0, 0);
        final Location b = new Location(world, 3, 10, 4);

        assertEquals(Math.sqrt(9 + 100 + 16), UtilMath.offset(a, b), 1e-9);
        assertEquals(5.0, UtilMath.offset2d(a, b), 1e-9);
        assertEquals(10.0, a.getY() + b.getY(), "the locations themselves keep their height");
    }

    @Test
    @DisplayName("The vector forms change the vectors they are given: offset subtracts, offset2d flattens both")
    void vectorFormsChangeTheirArguments() {
        final Vector a = new Vector(3, 10, 4);
        final Vector b = new Vector(0, 2, 0);

        assertEquals(5.0, UtilMath.offset2d(a, b), 1e-9);
        assertEquals(0.0, a.getY());
        assertEquals(0.0, b.getY());

        final Vector c = new Vector(1, 1, 1);
        UtilMath.offset(c, new Vector(1, 1, 1));
        assertEquals(new Vector(0, 0, 0), c);
    }

    @Test
    @DisplayName("Angles are in degrees, and rotating moves a vector part of the way to its target")
    void anglesAndRotation() {
        assertEquals(90.0, UtilMath.getAngle(new Vector(1, 0, 0), new Vector(0, 0, 1)), 1e-4);
        assertEquals(new Vector(0.75, 0, 0.25),
                UtilMath.rotateTo(new Vector(1, 0, 0), new Vector(0, 0, 1), 0.25f));
    }

    @Test
    @DisplayName("A solid sphere holds every block within the radius, and a hollow one only its shell")
    void spheres() {
        final Location centre = new Location(world, 0, 64, 0);

        final Set<Location> solid = UtilMath.sphere(centre, 2, false);
        final Set<Location> hollow = UtilMath.sphere(centre, 2, true);

        assertEquals(33, solid.size());
        assertTrue(solid.contains(centre));
        assertFalse(hollow.contains(centre));
        assertTrue(hollow.contains(new Location(world, 2, 64, 0)));
        assertTrue(hollow.size() < solid.size());
    }

    @Test
    @DisplayName("Making a flat set hollow keeps the blocks missing a side neighbour")
    void flatHollow() {
        final Set<Location> square = Set.of(
                new Location(world, 0, 0, 0), new Location(world, 1, 0, 0), new Location(world, -1, 0, 0),
                new Location(world, 0, 0, 1), new Location(world, 0, 0, -1));

        final Set<Location> edge = UtilMath.makeHollow(square, false);

        assertEquals(4, edge.size());
        assertFalse(edge.contains(new Location(world, 0, 0, 0)));
    }

    @Test
    @DisplayName("A typed integer is clamped to its range, and text that isn't a number is the minimum")
    void clampedIntegers() {
        assertEquals(5, UtilMath.getInteger("5", 1, 10));
        assertEquals(10, UtilMath.getInteger("50", 1, 10));
        assertEquals(1, UtilMath.getInteger("-3", 1, 10));
        assertEquals(1, UtilMath.getInteger("five", 1, 10));
    }

    @Test
    @DisplayName("Rounding keeps the given decimal places, and negative places are refused")
    void rounding() {
        assertEquals(3.14, UtilMath.round(3.14159, 2));
        assertEquals(3.0, UtilMath.round(2.5, 0));
        assertThrows(IllegalArgumentException.class, () -> UtilMath.round(1, -1));
    }

    @RepeatedTest(20)
    @DisplayName("Random numbers stay in their range, except a Long, which isn't bounded")
    void randomNumbers() {
        assertTrue(UtilMath.randomInt(5) < 5);
        final int ranged = UtilMath.randomInt(3, 6);
        assertTrue(ranged >= 3 && ranged < 6);
        final double d = UtilMath.randDouble(1, 2);
        assertTrue(d >= 1 && d < 2);
        final int i = UtilMath.getRandomNumber(1, 3, Integer.class);
        assertTrue(i >= 1 && i <= 3);
        final byte b = UtilMath.getRandomNumber((byte) 1, (byte) 3, Byte.class);
        assertTrue(b >= 1 && b <= 3);
        final short s = UtilMath.getRandomNumber((short) 1, (short) 3, Short.class);
        assertTrue(s >= 1 && s <= 3);
        final float f = UtilMath.getRandomNumber(1f, 2f, Float.class);
        assertTrue(f >= 1 && f <= 2);
        final double dd = UtilMath.getRandomNumber(1.0, 2.0, Double.class);
        assertTrue(dd >= 1 && dd <= 2);
        UtilMath.getRandomNumber(1L, 3L, Long.class);
        assertThrows(IllegalArgumentException.class,
                () -> UtilMath.getRandomNumber(BigDecimal.ONE, BigDecimal.TEN, BigDecimal.class));
    }
}
