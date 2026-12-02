package me.mykindos.betterpvp.core.utilities.location;

import me.mykindos.betterpvp.core.framework.TeleportRules;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pins what the location helpers answer about facing, geometry, surfaces, nearby entities and teleports. */
@DisplayName("Location helpers")
class LocationHelpersTest {

    private static final double EPSILON = 1e-6;

    private static ServerMock server;
    private static WorldMock world;
    private static WorldMock otherWorld;

    @BeforeAll
    static void start() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("locations");
        otherWorld = server.addSimpleWorld("elsewhere");
    }

    @AfterAll
    static void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a box has eight corners at its min and max on each axis")
    void boundingBoxCorners() {
        final BoundingBox box = new BoundingBox(0, 0, 0, 1, 2, 3);
        final Set<Location> corners = Geometry.getBoundingBoxCorners(world, box);

        assertEquals(8, corners.size());
        assertTrue(corners.contains(new Location(world, 0, 0, 0)));
        assertTrue(corners.contains(new Location(world, 1, 2, 3)));
        assertTrue(corners.contains(new Location(world, 1, 0, 3)));
    }

    @Test
    @DisplayName("a circle has evenly spaced points at the radius, and a sphere's points all sit on its surface")
    void circleAndSphere() {
        final Location center = new Location(world, 10, 100, 10);
        final List<Location> circle = Geometry.getCircumference(center, 2, 4);
        assertEquals(4, circle.size());
        circle.forEach(point -> assertEquals(2, point.distance(center), EPSILON));

        final List<Location> sphere = Geometry.getSphere(center, 3, 4);
        assertFalse(sphere.isEmpty());
        sphere.forEach(point -> assertEquals(3, point.distance(center), EPSILON));
        assertEquals(new Location(world, 10, 100, 10), center);

        assertThrows(IllegalStateException.class, () -> Geometry.getCircumference(center, 0, 4));
        assertThrows(IllegalStateException.class, () -> Geometry.getSphere(center, 0, 4));
    }

    @Test
    @DisplayName("a fixed angle of zero points north, and the angle turns around the vertical axis")
    void angleDistance() {
        final Location reference = new Location(world, 0, 100, 0, 45, 0);
        final Location north = Facing.fromFixedAngleDistance(reference, 3, 0);
        assertEquals(0, north.getX(), EPSILON);
        assertEquals(-3, north.getZ(), EPSILON);

        final Location turned = Facing.fromFixedAngleDistance(reference, 3, 90);
        assertEquals(-3, turned.getX(), EPSILON);
        assertEquals(0, turned.getZ(), EPSILON);

        final Location facingEast = new Location(world, 0, 100, 0).setDirection(new Vector(1, 0, 0));
        final Location ahead = Facing.fromAngleDistance(facingEast, 2, 0);
        assertEquals(2, ahead.getX(), EPSILON);

        assertThrows(IllegalArgumentException.class, () -> Facing.fromAngleDistance(facingEast, 0, 0));
    }

    @Test
    @DisplayName("a location is in front when it falls inside the field of view, and never without line of sight")
    void inFront() {
        assertEquals(73f, Facing.DEFAULT_FOV);

        final LivingEntity viewer = mock(LivingEntity.class);
        final Location eye = new Location(world, 0, 100, 0).setDirection(new Vector(0, 0, -1));
        when(viewer.getEyeLocation()).thenAnswer(invocation -> eye.clone());
        when(viewer.hasLineOfSight(any(Location.class))).thenReturn(true);

        assertTrue(Facing.isInFront(viewer, new Location(world, 0, 100, -5)));
        assertFalse(Facing.isInFront(viewer, new Location(world, 0, 100, 5)));
        assertFalse(Facing.isInFront(viewer, new Location(world, 5, 100, -1), 30f));
        assertTrue(Facing.isInFront(viewer, new Location(world, 5, 100, -1), 90f));

        when(viewer.hasLineOfSight(any(Location.class))).thenReturn(false);
        assertFalse(Facing.isInFront(viewer, new Location(world, 0, 100, -5)));
        assertTrue(Facing.isInFront(viewer, new Location(world, 0, 100, -5), 30, false));
    }

    @Test
    @DisplayName("a box copied to a location stands on it, centred, and non-finite input is refused")
    void copyBox() {
        final BoundingBox box = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        final BoundingBox copied = Geometry.copyAABBToLocation(box, new Location(world, 10, 64, 10));

        assertEquals(64, copied.getMinY(), EPSILON);
        assertEquals(65.8, copied.getMaxY(), EPSILON);
        assertEquals(10, copied.getCenterX(), EPSILON);
        assertEquals(10, copied.getCenterZ(), EPSILON);

        assertThrows(IllegalArgumentException.class,
                () -> Geometry.copyAABBToLocation(box, new Location(world, Double.NaN, 64, 10)));
    }

    @Test
    @DisplayName("the closest surface is the top of the solid column, above or below, within the height limit")
    void surfaces() {
        stone(20, 100, 20);
        stone(20, 101, 20);

        final Location above = new Location(world, 20.5, 105, 20.5);
        final Optional<Location> surface = Surfaces.getClosestSurfaceBlock(above, 10, true);
        assertTrue(surface.isPresent());
        assertEquals(101, surface.get().getY(), EPSILON);
        assertEquals(20.5, surface.get().getX(), EPSILON);

        final Location inside = new Location(world, 20.5, 100, 20.5);
        assertEquals(101, Surfaces.getClosestSurfaceBlock(inside, 10, false).orElseThrow().getY(), EPSILON);
        assertEquals(20, Surfaces.getClosestSurfaceBlock(inside, 10, false).orElseThrow().getX(), EPSILON);
        assertTrue(Surfaces.getClosestSurfaceBlock(above, 2, false).isEmpty());

        final Optional<Location> below = Surfaces.getClosestSurfaceBelow(above, 10);
        assertTrue(below.isPresent());
        assertEquals(101, below.get().getY(), EPSILON);
        assertTrue(Surfaces.getClosestSurfaceBelow(above, 2).isEmpty());
    }

    @Test
    @DisplayName("teleport coordinates are absolute, or relative with a tilde, and default to spawn")
    void teleportCoordinates() {
        final Location from = new Location(world, 10, 70, -5);

        final Location absolute = Teleports.getTeleportLocation(from, new String[]{"1", "2", "3"});
        assertEquals(new Vector(1, 2, 3), absolute.toVector());

        final Location relative = Teleports.getTeleportLocation(from, new String[]{"~1", "~", "~-2"});
        assertEquals(new Vector(11, 70, -7), relative.toVector());

        final Location spawn = Teleports.getTeleportLocation(from, new String[]{"1"});
        assertEquals(world.getSpawnLocation(), spawn);
    }

    @Test
    @DisplayName("the midpoint is halfway, and the distance across worlds is the largest double")
    void midpointAndDistance() {
        final Location a = new Location(world, 0, 0, 0);
        final Location b = new Location(world, 4, 6, 8);
        assertEquals(new Vector(2, 3, 4), Geometry.getMidpoint(a, b).toVector());
        assertEquals(b.distance(a), Geometry.getDistance(a, b), EPSILON);
        assertEquals(Double.MAX_VALUE, Geometry.getDistance(a, new Location(otherWorld, 0, 0, 0)));
    }

    @Test
    @DisplayName("a ray trace through open air travels the full distance, and a box in open air is not shifted")
    void openAir() {
        final Location origin = new Location(world, 40.5, 110, 40.5);
        final BoundingBox box = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);

        final Location end = Teleports.gracefulRayTrace(origin, new Vector(1, 0, 0), 5, box, location -> true).orElseThrow();
        assertEquals(45.5, end.getX(), EPSILON);
        assertEquals(110, end.getY(), EPSILON);

        final Location stopped = Teleports.gracefulRayTrace(origin, new Vector(1, 0, 0), 5, box,
                location -> location.getX() < 42).orElseThrow();
        assertTrue(stopped.getX() < 42);

        assertEquals(origin, Teleports.shiftOutOfBlocks(origin, box));
    }

    @Test
    @DisplayName("an entity's ray trace stops where the teleport rules it is given stop allowing it")
    void teleportRules() {
        final Location origin = new Location(world, 40.5, 110, 40.5);
        final BoundingBox box = new BoundingBox(0, 0, 0, 0.6, 1.8, 0.6);
        final TeleportRules rules = mock(TeleportRules.class);
        when(rules.allows(any(), any())).thenAnswer(call -> call.<Location>getArgument(1).getX() < 43);

        final Location end = Teleports.gracefulRayTrace(rules, server.addPlayer(), origin, new Vector(1, 0, 0), 5,
                box, location -> true).orElseThrow();

        assertTrue(end.getX() < 43);
    }

    @Test
    @DisplayName("nearby entities are those in loaded chunks within the radius, and the living filter drops the rest")
    void nearby() {
        final World mockWorld = mock(World.class);
        final Chunk chunk = mock(Chunk.class);
        when(mockWorld.isChunkLoaded(anyInt(), anyInt())).thenReturn(false);
        when(mockWorld.isChunkLoaded(0, 0)).thenReturn(true);
        when(mockWorld.getChunkAt(0, 0)).thenReturn(chunk);

        final LivingEntity close = entityAt(LivingEntity.class, mockWorld, 3, 0, 0);
        final Entity closeItem = entityAt(Entity.class, mockWorld, 0, 2, 0);
        final LivingEntity far = entityAt(LivingEntity.class, mockWorld, 4, 4, 4);
        when(chunk.getEntities()).thenReturn(new Entity[]{close, closeItem, far});

        final Location center = new Location(mockWorld, 0, 0, 0);
        assertEquals(List.of(close, closeItem), Nearby.getNearbyEntities(center, 5));
        assertEquals(List.of(close), Nearby.getNearbyLivingEntities(center, 5));
    }

    private static <T extends Entity> T entityAt(Class<T> type, World in, double x, double y, double z) {
        final T entity = mock(type);
        when(entity.getLocation()).thenReturn(new Location(in, x, y, z));
        return entity;
    }

    private static void stone(int x, int y, int z) {
        final Block block = world.getBlockAt(x, y, z);
        block.setType(Material.STONE);
    }
}
