package me.mykindos.betterpvp.core.utilities.location;

import com.google.common.base.Preconditions;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

/**
 * Whether a location lies in front of an entity, and points at a distance and angle from a location.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Facing {

    /**
     * The default field of view (FOV) value used within the class. This value is represented in degrees
     * and determines the viewing angle. It is commonly used in calculations related to field of vision
     * for entities or players in the context of game mechanics.
     */
    public static final float DEFAULT_FOV = 73f;

    /**
     * Checks if a given location is in front of a specified living entity within a default field of view.
     *
     * @param entity the living entity whose field of view is being checked
     * @param other  the location being checked for whether it is in front of the entity
     * @return true if the location is in front of the entity within the default field of view, false otherwise
     */
    public static boolean isInFront(final LivingEntity entity, final Location other) {
        return isInFront(entity, other, DEFAULT_FOV);
    }

    /**
     * Checks if a given location is in front of a living entity within a specified angle.
     *
     * @param entity the living entity whose viewpoint will be considered
     * @param other  the location to check if it's in front of the entity
     * @param angle  the maximum angle in degrees within which the location is considered in front
     * @return true if the location is within the specified angle in front of the entity, false otherwise
     */
    public static boolean isInFront(final LivingEntity entity, final Location other, final float angle) {
        return isInFront(entity, other, angle, true);
    }

    public static boolean isInFront(final LivingEntity entity, final Location other, final double angle, final boolean lineOfSight) {
        if (lineOfSight && !entity.hasLineOfSight(other)) {
            return false;
        }

        final Vector direction = entity.getEyeLocation().getDirection(); // This is already normalized
        final Vector lineToLocation = other.subtract(entity.getEyeLocation()).toVector().normalize();
        final double angle2 = Math.toDegrees(lineToLocation.angle(direction));
        return Math.abs(angle2) <= angle;
    }

    /**
     * Calculates a new {@link Location} at a fixed angle and distance from a reference location.
     * The angle is measured in degrees clockwise from the north direction of the reference location.
     * The distance is specified as the radius.
     *
     * @param reference the reference {@link Location} from which the calculation is based
     * @param radius    the distance to the new location, must be greater than zero
     * @param degree    the angle in degrees clockwise from the north direction of the reference location
     * @return a new {@link Location} object representing the calculated position
     */
    public static Location fromFixedAngleDistance(final Location reference, final double radius, final double degree) {
        final Location north = reference.clone().setDirection(BlockFace.NORTH.getDirection());
        return fromAngleDistance(north, radius, degree);
    }

    /**
     * Calculates a new Location based on a reference Location, a radius, and an angle.
     * The resulting Location is computed by rotating a vector around the Y-axis by
     * the specified angle and adding it to the reference location.
     *
     * @param reference the reference Location used as the base point
     * @param radius    the radius or distance from the reference Location; must be greater than 0
     * @param degree    the angle in degrees to rotate around the Y-axis
     * @return the new Location calculated based on the input parameters
     * @throws IllegalArgumentException if the radius is not greater than 0
     */
    public static Location fromAngleDistance(final Location reference, final double radius, final double degree) {
        Preconditions.checkArgument(radius > 0, "Radius must be greater than 0");
        final Vector direction = reference.getDirection(); // unit-vector in the direction of the reference location
        direction.multiply(radius); // multiply by the radius to get a full-length vector in the direction of the reference
        direction.rotateAroundY(Math.toRadians(degree)); // rotate the vector around the y-axis by the specified angle
        return reference.clone().add(direction);
    }

}
