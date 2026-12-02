package me.mykindos.betterpvp.core.utilities.location;

import com.google.common.base.Preconditions;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shapes built from locations and boxes: corners, circles, spheres, midpoints and distances, and debug outlines.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Geometry {

    /**
     * Calculates and returns a set of all corner locations that define the given bounding box
     * within the specified world. The bounding box is represented by its minimum and maximum
     * coordinates along the X, Y, and Z axes.
     *
     * @param world       the world in which the bounding box is located
     * @param boundingBox the bounding box object providing the boundaries for the calculation
     * @return a set of {@code Location} objects representing the eight corner points of the bounding box
     */
    public static Set<Location> getBoundingBoxCorners(final World world, final BoundingBox boundingBox) {
        return new HashSet<>(Arrays.asList(
                new Location(world, boundingBox.getMinX(), boundingBox.getMinY(), boundingBox.getMinZ()),
                new Location(world, boundingBox.getMinX(), boundingBox.getMinY(), boundingBox.getMaxZ()),
                new Location(world, boundingBox.getMaxX(), boundingBox.getMinY(), boundingBox.getMinZ()),
                new Location(world, boundingBox.getMaxX(), boundingBox.getMinY(), boundingBox.getMaxZ()),
                new Location(world, boundingBox.getMinX(), boundingBox.getMaxY(), boundingBox.getMinZ()),
                new Location(world, boundingBox.getMinX(), boundingBox.getMaxY(), boundingBox.getMaxZ()),
                new Location(world, boundingBox.getMaxX(), boundingBox.getMaxY(), boundingBox.getMinZ()),
                new Location(world, boundingBox.getMaxX(), boundingBox.getMaxY(), boundingBox.getMaxZ())
        ));
    }

    /**
     * Calculates the set of points representing the circumference of a circle.
     *
     * @param center the center location of the circle
     * @param radius the radius of the circle (must be greater than 0)
     * @param points the number of points to generate on the circumference
     * @return a list of locations evenly distributed along the circumference
     */
    public static List<Location> getCircumference(final Location center, final double radius, final int points) {
        Preconditions.checkState(radius > 0, "Radius must be greater than 0");
        final List<Location> circle = new ArrayList<>();
        final int increment = 360 / points;
        for (int i = 0; i < 360; i += increment) {
            circle.add(Facing.fromFixedAngleDistance(center, radius, i));
        }
        return circle;
    }

    /**
     * Generates a list of {@link Location} points that form a spherical shape based on the specified
     * center location, radius, and number of points.
     *
     * @param location the center {@link Location} of the sphere
     * @param radius   the radius of the sphere, must be greater than 0
     * @param points   the number of points used to construct the sphere
     * @return a {@link List} of {@link Location} instances representing the sphere
     * @throws IllegalStateException if the radius is not greater than 0
     */
    public static List<Location> getSphere(final Location location, final double radius, final int points) {
        Preconditions.checkState(radius > 0, "Radius must be greater than 0");
        final List<Location> sphere = new ArrayList<>();
        for (double i = 0; i <= Math.PI; i += Math.PI / points) {
            double currentRadius = Math.sin(i) * radius;
            double y = Math.cos(i) * radius;
            for (double a = 0; a < Math.PI * 2; a += Math.PI / points) {
                double x = Math.cos(a) * currentRadius;
                double z = Math.sin(a) * currentRadius;
                location.add(x, y, z);
                sphere.add(location.clone());
                location.subtract(x, y, z);
            }
        }
        return sphere;
    }

    /**
     * Copies the dimensions and center of the specified bounding box to a new location.
     * This is done by adjusting the location to center the bounding box and scaling it
     * proportionally based on its dimensions.
     *
     * @param boundingBox            the bounding box whose dimensions and size are to be copied
     * @param boundingBoxFloorCenter the target location representing the new center for the bounding box's floor
     * @return a new bounding box centered at the specified location, with dimensions identical to the input bounding box
     */
    public static BoundingBox copyAABBToLocation(final BoundingBox boundingBox, final Location boundingBoxFloorCenter) {
        // Validate that all dimensions are finite
        double widthX = boundingBox.getWidthX();
        double height = boundingBox.getHeight();
        double widthZ = boundingBox.getWidthZ();

        if (!Double.isFinite(widthX) || !Double.isFinite(height) || !Double.isFinite(widthZ)) {
            throw new IllegalArgumentException("BoundingBox dimensions must be finite: widthX=" + widthX +
                    ", height=" + height + ", widthZ=" + widthZ);
        }

        // Validate that the center location coordinates are finite
        double centerX = boundingBoxFloorCenter.getX();
        double centerY = boundingBoxFloorCenter.getY();
        double centerZ = boundingBoxFloorCenter.getZ();

        if (!Double.isFinite(centerX) || !Double.isFinite(centerY) || !Double.isFinite(centerZ)) {
            throw new IllegalArgumentException("BoundingBox center location must be finite: x=" + centerX +
                    ", y=" + centerY + ", z=" + centerZ);
        }

        return BoundingBox.of(
                boundingBoxFloorCenter.clone().add(0.0, height / 2, 0.0),
                widthX / 2,
                height / 2,
                widthZ / 2
        );
    }

    /**
     * Calculates the midpoint between two given locations.
     *
     * @param min the first location, representing one corner of the bounding area
     * @param max the second location, representing the opposite corner of the bounding area
     * @return a {@code Location} object representing the midpoint between the provided locations
     */
    public static Location getMidpoint(Location min, Location max) {
        return new Location(min.getWorld(),
                (min.getX() + max.getX()) / 2,
                (min.getY() + max.getY()) / 2,
                (min.getZ() + max.getZ()) / 2);
    }

    public static double getDistance(Location locationA, Location locationB) {
        if (locationA.getWorld().equals(locationB.getWorld())) {
            return locationA.distance(locationB);
        }

        return Double.MAX_VALUE;
    }
    /**
     * Draws the bounding box by connecting its corners using lines.
     *
     * @param box the bounding box that defines the dimensions for rendering
     */
    public static void drawBoundingBox(BoundingBox box) {
        final double minX = box.getMinX();
        final double minY = box.getMinY();
        final double minZ = box.getMinZ();
        final double maxX = box.getMaxX();
        final double maxY = box.getMaxY();
        final double maxZ = box.getMaxZ();
        final World world = Bukkit.getWorlds().get(0);

        final Location maxMaxMax = new Vector(maxX, maxY, maxZ).toLocation(world);
        final Location maxMaxMin = new Vector(maxX, maxY, minZ).toLocation(world);
        final Location maxMinMax = new Vector(maxX, minY, maxZ).toLocation(world);
        final Location maxMinMin = new Vector(maxX, minY, minZ).toLocation(world);
        final Location minMaxMax = new Vector(minX, maxY, maxZ).toLocation(world);
        final Location minMaxMin = new Vector(minX, maxY, minZ).toLocation(world);
        final Location minMinMax = new Vector(minX, minY, maxZ).toLocation(world);
        final Location minMinMin = new Vector(minX, minY, minZ).toLocation(world);

        drawBetween(maxMaxMax, maxMaxMin);
        drawBetween(maxMaxMax, maxMinMax);
        drawBetween(maxMaxMax, minMaxMax);
        drawBetween(maxMaxMin, maxMinMin);
        drawBetween(maxMaxMin, minMaxMin);
        drawBetween(maxMinMax, maxMinMin);
        drawBetween(maxMinMax, minMinMax);
        drawBetween(minMaxMax, minMaxMin);
        drawBetween(minMaxMax, minMinMax);
        drawBetween(minMaxMin, minMinMin);
        drawBetween(minMinMax, minMinMin);
        drawBetween(maxMinMin, minMinMin);
    }

    /**
     * Draws a visual line with particles between two locations.
     * The line is visualized using red particles and is visible to nearby players.
     *
     * @param start the starting location of the line
     * @param end   the ending location of the line
     */
    public static void drawBetween(Location start, Location end) {
        final VectorLine line = VectorLine.withStepSize(start, end, 0.15);
        for (Location location : line.toLocations()) {
            Particle.DUST.builder().location(location).color(Color.RED).receivers(50).spawn();
        }
    }
}
