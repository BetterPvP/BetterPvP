package me.mykindos.betterpvp.core.utilities.model.selector.shape.impl;

import me.mykindos.betterpvp.core.utilities.model.selector.origin.LocationOrigin;
import me.mykindos.betterpvp.core.utilities.model.selector.origin.SelectorOrigin;
import me.mykindos.betterpvp.core.utilities.model.selector.shape.RotatableShape;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The shapes abilities select targets with. Each takes in what lies inside it from its origin's position and facing,
 * turned further by its own extra pitch and yaw, and a hitbox counts when any part of it reaches inside.
 */
class SelectorShapesTest {

    private final World world = mock(World.class);

    @Test
    void aBoxHoldsWhatIsWithinItsHalfExtents() {
        final BoxShape box = new BoxShape(1, 2, 3);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(box.contains(origin, new Vector(0.9, 1.9, 2.9)));
        assertFalse(box.contains(origin, new Vector(1.1, 0, 0)));
        assertFalse(box.contains(origin, new Vector(0, 0, 3.1)));
        assertEquals(Math.sqrt(14), box.getBoundingRadius(), 1e-9);
    }

    @Test
    void aBoxTurnsWithItsOrigin() {
        final BoxShape longForward = new BoxShape(0.5, 1, 5);

        assertTrue(longForward.contains(facing(0, 0), new Vector(0, 0, 4)));
        assertFalse(longForward.contains(facing(0, 0), new Vector(4, 0, 0)));
        // Facing yaw 90 looks down negative x
        assertTrue(longForward.contains(facing(0, 90), new Vector(-4, 0, 0)));
        assertFalse(longForward.contains(facing(0, 90), new Vector(0, 0, 4)));
        assertTrue(longForward.withRotation(0, 90).contains(facing(0, 0), new Vector(-4, 0, 0)));
    }

    @Test
    void aBoxCatchesHitboxesThatReachIntoIt() {
        final BoxShape box = new BoxShape(1, 1, 1);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(box.intersects(origin, new BoundingBox(0.5, 0.5, 0.5, 3, 3, 3)));
        assertFalse(box.intersects(origin, new BoundingBox(1.5, 0, 0, 3, 1, 1)));
        // Turned 45 degrees, the square points its sides, not its corner, at a box off that corner
        final BoundingBox nearCorner = new BoundingBox(1.05, -0.5, 1.05, 1.3, 0.5, 1.3);
        assertTrue(new BoxShape(1.2, 1, 1.2).intersects(origin, nearCorner));
        assertFalse(new BoxShape(1.2, 1, 1.2).withRotation(0, 45).intersects(origin, nearCorner));
    }

    @Test
    void aCylinderHoldsWhatIsWithinItsRadiusAndHeight() {
        final CylinderShape cylinder = new CylinderShape(2, 1);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(cylinder.contains(origin, new Vector(1.4, 0.9, 1.4)));
        assertFalse(cylinder.contains(origin, new Vector(1.5, 0, 1.5)));
        assertFalse(cylinder.contains(origin, new Vector(0, 1.1, 0)));
        assertEquals(Math.sqrt(5), cylinder.getBoundingRadius(), 1e-9);
    }

    @Test
    void aTippedCylinderLiesAlongItsTurnedAxis() {
        final RotatableShape tipped = new CylinderShape(0.5, 4).withRotation(90, 0);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(tipped.contains(origin, new Vector(0, 0, 3)));
        assertFalse(tipped.contains(origin, new Vector(0, 3, 0)));
        assertEquals(90, tipped.getAdditionalPitch());
        assertEquals(0, tipped.getAdditionalYaw());
    }

    @Test
    void aCylinderCatchesHitboxesThatReachIntoIt() {
        final CylinderShape cylinder = new CylinderShape(1, 2);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(cylinder.intersects(origin, new BoundingBox(0.5, -0.5, -0.5, 3, 0.5, 0.5)));
        assertFalse(cylinder.intersects(origin, new BoundingBox(1.2, -0.5, -0.5, 3, 0.5, 0.5)));
        assertTrue(cylinder.intersects(origin, new BoundingBox(-0.1, 1.9, -0.1, 0.1, 3, 0.1)));
    }

    @Test
    void aHitboxWhollyAboveACylinderIsNotCaught() {
        final CylinderShape disc = new CylinderShape(3, 0.4);

        assertFalse(disc.intersects(facing(0, 0), new BoundingBox(-0.3, 2, -0.3, 0.3, 3.8, 0.3)));
    }

    @Test
    void aDiscCatchesOnlyHitboxesThatReachIntoItsHeight() {
        final CylinderShape disc = new CylinderShape(3, 0.4);
        final SelectorOrigin origin = facing(0, 0);

        assertFalse(disc.intersects(origin, new BoundingBox(-0.3, -3.8, -0.3, 0.3, -2, 0.3)), "wholly below");
        assertTrue(disc.intersects(origin, new BoundingBox(2.5, 0.3, -0.3, 2.9, 2.1, 0.3)), "standing on its edge");
        assertFalse(disc.intersects(origin, new BoundingBox(3.1, -0.5, -0.3, 3.5, 1.3, 0.3)), "beside it");
    }

    @Test
    void anArcTakesInWhatIsAheadWithinItsReachAndSpread() {
        final ArcShape cone = new ArcShape(5, 90, 45);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(cone.contains(origin, new Vector(0, 0, 4)));
        assertTrue(cone.contains(origin, new Vector(0, 0, 0)), "its own origin");
        assertFalse(cone.contains(origin, new Vector(0, 0, 6)), "past its reach");
        assertFalse(cone.contains(origin, new Vector(0, 0, -4)), "behind");
        assertFalse(cone.contains(origin, new Vector(4, 0, 1)), "outside the horizontal spread");
        assertFalse(cone.contains(origin, new Vector(0, 3, 2)), "outside the vertical spread");
        assertEquals(5, cone.getBoundingRadius());
    }

    @Test
    void aRoundConeMeasuresOneAngleFromItsFacing() {
        final ArcShape round = new ArcShape(5, 60, 30);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(round.contains(origin, new Vector(0, 1, 4)));
        assertFalse(round.contains(origin, new Vector(0, 3, 3)));
        assertTrue(new ArcShape(5, 360, 180).contains(origin, new Vector(0, 0, -4)), "a full sphere");
    }

    @Test
    void anArcTurnsWithItsOrigin() {
        final ArcShape cone = new ArcShape(5, 60, 60);

        assertTrue(cone.contains(facing(0, 90), new Vector(-4, 0, 0)));
        assertFalse(cone.contains(facing(0, 90), new Vector(0, 0, 4)));
        assertTrue(cone.withRotation(0, 90).contains(facing(0, 0), new Vector(-4, 0, 0)));
    }

    @Test
    void anArcCatchesHitboxesItReaches() {
        final ArcShape cone = new ArcShape(5, 60, 60);
        final SelectorOrigin origin = facing(0, 0);

        assertTrue(cone.intersects(origin, new BoundingBox(-0.3, -1, 3, 0.3, 1, 3.6)), "straight ahead");
        assertTrue(cone.intersects(origin, new BoundingBox(1.2, -0.5, 2.5, 2.5, 0.5, 3.0)), "a corner inside");
        assertFalse(cone.intersects(origin, new BoundingBox(-0.3, -1, -3.6, 0.3, 1, -3)), "behind");
        assertFalse(cone.intersects(origin, new BoundingBox(-0.3, -1, 6, 0.3, 1, 7)), "out of reach");
    }

    @Test
    void aTallArcTakesInATargetBelowEyeLevelWhileLookingUp() {
        // Looking 50 degrees up, a target 30 degrees below eye level is 80 degrees off, inside a 180 degree spread
        final ArcShape tall = new ArcShape(5, 90, 180);
        final Vector belowAhead = new Vector(0, -Math.sin(Math.toRadians(30)), Math.cos(Math.toRadians(30)))
                .multiply(2);

        assertTrue(tall.contains(facing(-50, 0), belowAhead));
    }

    @Test
    void aTallArcTakesInATargetAboveEyeLevelWhileLookingDownButNotPastItsSpread() {
        final ArcShape tall = new ArcShape(5, 90, 180);
        final Vector aboveAhead = new Vector(0, Math.sin(Math.toRadians(30)), Math.cos(Math.toRadians(30))).multiply(2);
        final Vector steeplyAbove = new Vector(0, Math.sin(Math.toRadians(60)), Math.cos(Math.toRadians(60))).multiply(2);

        assertTrue(tall.contains(facing(50, 0), aboveAhead));
        assertFalse(tall.contains(facing(50, 0), steeplyAbove), "110 degrees off is past a 180 degree spread");
    }

    @Test
    void shapesRefuseSizesThatMakeNoSense() {
        assertThrows(IllegalArgumentException.class, () -> new BoxShape(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BoxShape(1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new CylinderShape(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new CylinderShape(1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ArcShape(0, 90, 90));
        assertThrows(IllegalArgumentException.class, () -> new ArcShape(1, 361, 90));
        assertThrows(IllegalArgumentException.class, () -> new ArcShape(1, 90, 0));
    }

    @Test
    void anOriginWithADirectionGetsItsPitchAndYawFromIt() {
        final SelectorOrigin up = direction(new Vector(0, 1, 0));
        final SelectorOrigin west = direction(new Vector(-1, 0, 0));
        final SelectorOrigin none = direction(null);

        assertEquals(-90, up.getPitch(), 1e-4);
        assertEquals(90, west.getYaw(), 1e-4);
        assertEquals(0, none.getPitch());
        assertEquals(0, none.getYaw());
    }

    @Test
    void aLocationOriginIsWhereItsLocationIs() {
        final Location location = new Location(world, 1, 2, 3, 45, 10);
        final LocationOrigin origin = new LocationOrigin(location);

        assertEquals(new Vector(1, 2, 3), origin.getPosition());
        assertEquals(world, origin.getWorld());
        assertEquals(location, origin.toLocation());
        assertEquals(45, origin.getYaw());
        assertEquals(10, origin.getPitch());
        assertEquals(location.getDirection(), origin.getOrientation());
    }

    private SelectorOrigin facing(float pitch, float yaw) {
        return new LocationOrigin(new Location(world, 0, 0, 0, yaw, pitch));
    }

    private SelectorOrigin direction(@Nullable Vector orientation) {
        return new SelectorOrigin() {
            @Override
            public World getWorld() {
                return world;
            }

            @Override
            public Vector getPosition() {
                return new Vector();
            }

            @Override
            public Location toLocation() {
                return new Location(world, 0, 0, 0);
            }

            @Override
            public @Nullable Vector getOrientation() {
                return orientation;
            }
        };
    }
}
