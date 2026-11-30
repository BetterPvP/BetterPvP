package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import com.google.common.base.Preconditions;
import com.google.common.base.Predicate;
import lombok.AccessLevel;
import lombok.CustomLog;
import lombok.NoArgsConstructor;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.utilities.location.Geometry;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Utility class for handling various location-based operations and manipulations.
 */
@CustomLog
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class UtilLocation {

    /**
     * Determines whether a block and a bounding box would collide based on the block's passability
     * and the collision between the bounding box and the block.
     *
     * @param block       The block to check for potential collision. Must not be null.
     * @param boundingBox The bounding box to check for potential collision. Must not be null.
     * @return {@code true} if the block is not passable and the bounding box collides with it;
     * {@code false} otherwise.
     */
    private static boolean wouldCollide(Block block, BoundingBox boundingBox) {
        return !block.isPassable() && BlockShapes.doesBoundingBoxCollide(boundingBox, block);
    }

    /**
     * Teleports the given entity forward in the direction it is facing by the specified distance.
     * The teleportation may involve collision checks, world border validation, and optional post-teleport
     * handling.
     *
     * @param entity           the {@link LivingEntity} to be teleported. Must not be null.
     * @param teleportDistance the distance (in blocks) to teleport the entity forward.
     * @param fallDamage       whether the entity should take fall damage as a result of the teleport.
     * @param then             an optional {@link Consumer} that receives a boolean indicating whether the teleportation
     *                         was successful. Can be null.
     */
    public static void teleportForward(final @NotNull LivingEntity entity, double teleportDistance, boolean fallDamage, @Nullable Consumer<Boolean> then) {
        teleportToward(entity, entity.getEyeLocation().getDirection(), teleportDistance, fallDamage, then);
    }

    /**
     * Teleports an entity toward a specified direction within a given distance, respecting world boundaries
     * and collision rules. The teleportation process checks for obstacles, suffocation, and line of sight,
     * and adjusts the final location to avoid phasing or getting stuck in blocks.
     *
     * @param entity           The entity to be teleported. Must not be null.
     * @param direction        The direction vector determining the teleportation direction. Must not be null.
     * @param teleportDistance The maximum distance the entity can be teleported.
     * @param fallDamage       Whether the entity should take fall damage upon teleportation.
     * @param then             An optional callback to handle the result of the teleportation operation (true if successful, false otherwise).
     */
    public static void teleportToward(final @NotNull LivingEntity entity, final @NotNull Vector direction, double teleportDistance, boolean fallDamage, @Nullable Consumer<Boolean> then) {
        // Stop raying if we don't have line of sight
        Optional<Location> teleportLocationOpt = gracefulRayTrace(entity, entity.getLocation(), direction, teleportDistance, entity.getBoundingBox(), entity::hasLineOfSight);

        if (teleportLocationOpt.isEmpty()) {
            // prevent teleport at all
            if (then != null) {
                then.accept(Boolean.FALSE);
            }
            return;
        }

        Location teleportLocation = teleportLocationOpt.get();

        // Adjust pitch and yaw to match the direction they are facing
        teleportLocation.setPitch(entity.getLocation().getPitch());
        teleportLocation.setYaw(entity.getLocation().getYaw());

        // Shift them out of the location to avoid PHASING and SUFFOCATION
        entity.leaveVehicle();

        // Teleport
        // Asynchronously because, for some reason, spigot fires PlayerInteractEvent twice if the entity looks at a block
        // causing them to use the skill again after being teleported
        // teleportAsync somehow fixes that
        entity.teleportAsync(teleportLocation).thenAccept(result -> {
            if (!fallDamage) {
                entity.setFallDistance(0);
            }

            if (then != null) {
                then.accept(result);
            }
        });
    }

    public static Optional<Location> gracefulRayTrace(final @NotNull Location origin, final @NotNull Vector direction, double teleportDistance, final @NotNull BoundingBox boundingBox, final @NotNull Predicate<@NotNull Location> predicate) {
        return gracefulRayTrace(null, origin, direction, teleportDistance, boundingBox, predicate);
    }

    public static Optional<Location> gracefulRayTrace(final @Nullable LivingEntity entity, final @NotNull Location origin,
                                                      final @NotNull Vector direction, double teleportDistance,
                                                      final @NotNull BoundingBox boundingBox,
                                                      final @NotNull Predicate<@NotNull Location> predicate) {
        // Iterate from their location to their destination
        // Modify the base location by the direction they are facing
        direction.normalize();
        Location teleportLocation = origin.clone();
        WorldBorder worldBorder = teleportLocation.getWorld().getWorldBorder();

        final int iterations = (int) Math.ceil(teleportDistance / 0.2f);
        for (int i = 1; i <= iterations; i++) {
            // Extend their location by the direction they are facing by 0.2 blocks per iteration
            final Vector increment = direction.clone().multiply(0.2 * i);
            final Location newLocation = origin.clone().add(increment);

            if (!worldBorder.isInside(newLocation)) {
                return Optional.empty();
            }

            try {
                // Get the bounding box of the entity as if they were standing on the new location
                BoundingBox relativeBoundingBox = Geometry.copyAABBToLocation(boundingBox.clone(), newLocation);

                // Only cancel for collision if the block isn't passable AND we hit its collision shape
                final Location blockOnTop = newLocation.clone().add(0, 1.0, 0);
                if (wouldCollide(blockOnTop.getBlock(), relativeBoundingBox)) {
                    break;
                }

                // We know they won't suffocate because we checked the block above them
                // Now check their feet and see if we can skip this block to allow for through-block flash
                Location newTeleportLocation = newLocation;
                if (wouldCollide(newLocation.getBlock(), relativeBoundingBox)) {
                    // If the block at their feet is not passable, try to skip it IF
                    // and ONLY IF there isn't a third block above forming a 1x1 gap
                    // This allows for through-block flash
                    if (!blockOnTop.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()) {
//                if (wouldCollide(blockOnTop.clone().add(0.0, 1.0, 0.0).getBlock(), relativeBoundingBox)) {
                        break;
                    }

                    // At this point, we can ATTEMPT to skip the block at their feet
                    final Vector horizontalIncrement = increment.clone().setY(0);
                    final Location frontLocation = origin.clone().add(horizontalIncrement);
                    relativeBoundingBox = Geometry.copyAABBToLocation(boundingBox.clone(), frontLocation);
                    if (wouldCollide(frontLocation.getBlock(), relativeBoundingBox)
                            || wouldCollide(frontLocation.clone().add(0, boundingBox.getHeight() / 2, 0).getBlock(), relativeBoundingBox)
                            || wouldCollide(frontLocation.clone().add(0, boundingBox.getHeight(), 0).getBlock(), relativeBoundingBox)) {
                        continue; // Cancel if that block we're skipping to is not passable
                    }

                    newTeleportLocation = frontLocation;
                }

                final Location headBlock = newTeleportLocation.clone().add(0.0, relativeBoundingBox.getHeight(), 0.0);
                if (wouldCollide(headBlock.getBlock(), relativeBoundingBox)) {
                    break; // Stop raying if we hit a block above their head
                }

                if (!predicate.test(newTeleportLocation) || !predicate.test(headBlock)) {
                    break;
                }

                if (!validateTeleportLocation(entity, newTeleportLocation) || !validateTeleportLocation(entity, headBlock)) {
                    break;
                }

                teleportLocation = newTeleportLocation;
            } catch (IllegalArgumentException ex) {
                log.warn("Invalid argument provided to copyAABBToLocation", ex).submit();
                return Optional.empty();
            }
        }

        teleportLocation = UtilLocation.shiftOutOfBlocks(teleportLocation, boundingBox);
        teleportLocation = constrainToTeleportRules(entity, teleportLocation, direction, boundingBox);
        return Optional.of(teleportLocation);
    }

    private static boolean validateTeleportLocation(@Nullable LivingEntity entity, @NotNull Location location) {
        if (entity == null) {
            return true;
        }

        final TeleportRules gate = Core.getPlugin(Core.class).getInjector().getInstance(TeleportRules.class);
        return gate.allows(entity, location);
    }

    private static @NotNull Location constrainToTeleportRules(@Nullable LivingEntity entity, @NotNull Location location,
                                                              @NotNull Vector direction, @NotNull BoundingBox boundingBox) {
        if (entity == null) {
            return location;
        }

        final Location adjusted = location.clone();
        final Vector backwards = direction.clone().normalize().multiply(-0.1);
        if (backwards.lengthSquared() == 0) {
            return adjusted;
        }

        for (int i = 0; i < 20; i++) {
            final Location headBlock = adjusted.clone().add(0.0, boundingBox.getHeight(), 0.0);
            if (validateTeleportLocation(entity, adjusted) && validateTeleportLocation(entity, headBlock)) {
                return adjusted;
            }

            adjusted.add(backwards);
        }

        return adjusted;
    }

    /**
     * Adjusts the given location out of any intersecting blocks to prevent collisions.
     * The method modifies and returns a new location that is repositioned outside of any obstructing block.
     *
     * @param boundingBoxFloor the initial location representing the floor of the bounding box. This is used as
     *                         the base location for determining collisions, and is modified during the process.
     * @param boundingBox      the bounding box representing the area to check for collisions. It is used to detect
     *                         overlaps with blocks in the world.
     * @return a modified location, shifted out of colliding blocks, ensuring the bounding box does not intersect
     * with impassable or obstructive blocks in the world.
     */
    public static Location shiftOutOfBlocks(Location boundingBoxFloor, final BoundingBox boundingBox) {
        boundingBoxFloor = boundingBoxFloor.clone(); // Clone it because we're going to modify it
        final BoundingBox effectiveAABB = Geometry.copyAABBToLocation(boundingBox, boundingBoxFloor);

        final World world = boundingBoxFloor.getWorld();
        // check all corners of the player's bounding box and see if they are in a block
        final Set<Block> collidingBlocks = Geometry.getBoundingBoxCorners(world, effectiveAABB).stream().map(Location::getBlock).collect(Collectors.toSet());
        // add blocks under the player's bounding box
        collidingBlocks.addAll(collidingBlocks.stream().map(block -> block.getRelative(BlockFace.DOWN)).collect(Collectors.toSet()));

        // Remove passable blocks, players can stand in those. Also skip if we're not actually colliding with the block's shape
        collidingBlocks.removeIf(Block::isPassable);

        // Only shift if we're actually colliding with a block
        if (!collidingBlocks.isEmpty()) {
            // Shift the bounding box back by the difference between the player's bounding box and the block's bounding box
            for (final Block collidingBlock : collidingBlocks) {
                final Collection<BoundingBox> boundingBoxes = BlockShapes.getBoundingBoxes(collidingBlock);
                for (final BoundingBox collidingBox : boundingBoxes) {
                    if (!collidingBox.overlaps(effectiveAABB)) {
                        continue; // Skip if the box is not colliding with the block
                    }

                    final Vector blockAABB = new Vector((int) effectiveAABB.getCenterX(), collidingBox.getCenterY(), (int) effectiveAABB.getCenterZ());
                    final Vector directionToMove = blockAABB.clone().subtract(collidingBox.getCenter()).normalize();
                    final BoundingBox intersection = collidingBox.clone().intersection(effectiveAABB);

                    double deltaX = intersection.getWidthX() < intersection.getWidthZ() ? intersection.getWidthX() : 0f;
                    double deltaZ = intersection.getWidthX() > intersection.getWidthZ() ? intersection.getWidthZ() : 0f;
                    if (intersection.getHeight() <= 0.5) {
                        directionToMove.setY(1); // slabs and elevated blocks
                    }

                    effectiveAABB.shift(new Vector(
                            deltaX * Math.signum(directionToMove.getX()),
                            intersection.getHeight() * Math.signum(directionToMove.getY()),
                            deltaZ * Math.signum(directionToMove.getZ())));
                }
            }

            // Set the new location to the out-of-bounds location
            boundingBoxFloor.setX(effectiveAABB.getCenterX());
            boundingBoxFloor.setY(effectiveAABB.getMinY());
            boundingBoxFloor.setZ(effectiveAABB.getCenterZ());
        }

        return boundingBoxFloor;
    }

    /**
     * Retrieves a list of blocks that represent the surface of a box-shaped area
     * centered around a given location, within a specified radius and height.
     *
     * @param center the central location of the box
     * @param radius the radius extending outward from the center along the x and z axes (must be greater than 0)
     * @param height the maximum height above and below the center to search for surface blocks
     * @return a list of blocks that constitute the surface of the box within the specified area
     */
    public static List<Block> getBoxSurfaceBlocks(final Location center, final double radius, final double height) {
        Preconditions.checkState(radius > 0, "Radius must be greater than 0");
        final List<Block> blocks = new ArrayList<>();

        // Loop through all blocks in the radius within the same y-level as the center and get the closest surface block
        for (double x = -radius; x <= radius; x++) {
            for (double z = -radius; z <= radius; z++) {
                // Block at the same height as the center
                final Location blockLocation = center.clone().add(x, 0, z);
                // If there is a surface block, add it to the list
                getClosestSurfaceBlock(blockLocation, height, false).map(Location::getBlock).ifPresent(blocks::add);
            }
        }
        return blocks;
    }

    /**
     * Retrieves the closest surface block near a given location within the maximum world height.
     *
     * @param location the initial {@link Location} from which to start the search for the surface block
     * @param keepXZ   whether to fix the X and Z coordinates, searching only vertically along the Y-axis
     * @return an {@link Optional} containing the nearest {@link Block} on the surface if found, or an empty {@link Optional} if not found
     */
    public static Optional<Block> getClosestSurfaceBlock(final Location location, final boolean keepXZ) {
        return getClosestSurfaceBlock(location, location.getWorld().getMaxHeight(), keepXZ).map(Location::getBlock);
    }

    /**
     * Finds the closest surface block location relative to the provided location based on the height difference
     * and optionally maintains the X and Z coordinates of the original location.
     *
     * @param location            The initial location from which to begin the search.
     * @param maxHeightDifference The maximum allowable height difference for the surface block search.
     *                            If exceeded during the search, the method returns an empty result.
     * @param keepXZ              A boolean indicating whether the X and Z coordinates of the resulting location
     *                            should match the input location's X and Z coordinates.
     * @return An {@link Optional} containing the closest surface block's location if found,
     * or an empty {@link Optional} if no suitable surface block is within the height constraints.
     */
    public static Optional<Location> getClosestSurfaceBlock(final Location location, final double maxHeightDifference, final boolean keepXZ) {
        return getClosestSurfaceBlock(location, maxHeightDifference, keepXZ, BlockKinds::solid);
    }

    /**
     * Finds the closest surface block relative to the given location by traversing upwards and downwards
     * until a valid surface block is identified based on the specified conditions.
     *
     * @param location            the starting location from which the search begins
     * @param maxHeightDifference the maximum vertical distance allowed between the starting location and
     *                            the potential surface block
     * @param keepXZ              whether to maintain the X and Z coordinates of the original location in the result
     * @param filter              a predicate used to determine whether a block is considered non-solid (or passable)
     * @return an Optional containing the location of the closest surface block if one is found within the
     * height restrictions; otherwise, returns an empty Optional if no valid surface block can be located
     */
    public static Optional<Location> getClosestSurfaceBlock(final Location location, final double maxHeightDifference, final boolean keepXZ, final Predicate<Block> filter) {
        Preconditions.checkState(maxHeightDifference > 0, "Max height difference must be greater than 0");
        final int y = location.getBlockY();
        Block block = location.getBlock();
        while (filter.test(block)) { // Replacing the solid block with the one above it until we hit a non-solid block
            block = block.getRelative(BlockFace.UP);
            if (Math.abs(y - block.getY()) > maxHeightDifference) {
                return Optional.empty(); // If the block is too high, there wasn't a surface block
            }
        }
        // At this point, we have the highest non-solid block closest to the block. This could mean we already looped to the first non-solid
        // or we never looped at all because the location was already non-solid, which means we need to loop down to find the first solid
        while (!filter.test(block.getRelative(BlockFace.DOWN))) {
            block = block.getRelative(BlockFace.DOWN);
            if (Math.abs(y - block.getY()) > maxHeightDifference) {
                return Optional.empty(); // If the block is too low, means there were no surface-blocks relative to the location
            }
        }
        block = block.getRelative(BlockFace.DOWN); // Replace the non-solid block with the one below it
        final Location result = block.getLocation().clone();
        if (keepXZ) {
            result.setX(location.getX());
            result.setZ(location.getZ());
        }
        return Optional.of(result);
    }

    public static Optional<Location> getClosestSurfaceBelow(final Location location) {
        return getClosestSurfaceBelow(location, location.getY() - location.getWorld().getMinHeight());
    }

    public static Optional<Location> getClosestSurfaceBelow(final Location location, final double maxHeight) {
        return getClosestSurfaceBelow(location, maxHeight, loc -> BlockKinds.solid(loc.getBlock()));
    }

    public static Optional<Location> getClosestSurfaceBelow(final Location location, final double maxHeight, final @NotNull Predicate<@NotNull Location> filter) {
        Preconditions.checkState(maxHeight > 0, "Max height must be greater than 0");
        final Location clone = location.clone();
        while (Math.abs(clone.getY() - location.getY()) <= maxHeight) {
            if (filter.test(clone)) {
                return Optional.of(clone);
            }
            clone.add(0, -1, 0);
        }
        return Optional.empty();
    }

    /**
     * Calculates a new teleportation location based on the initial location and the provided coordinates.
     * The coordinates can be absolute or relative, using the `~` symbol for relative values.
     *
     * @param initialLocation the reference location from which calculations are based
     * @param coordinates     a string array of size 3 (x, y, z), where each value can be an absolute number
     *                        or a relative offset prefixed with `~`
     * @return the calculated Location object based on the provided coordinates. If invalid coordinates
     * are provided, the world spawn location is used as a fallback.
     */
    public static Location getTeleportLocation(Location initialLocation, String[] coordinates) {
        double x = 0, y = 0, z = 0;
        Location location = initialLocation.getWorld().getSpawnLocation();
        if (coordinates.length >= 3) {
            if (coordinates[0].startsWith("~")) {
                coordinates[0] = coordinates[0].substring(1);
                x = initialLocation.getX();
            }
            try {
                x += Double.parseDouble(coordinates[0]);
            } catch (NumberFormatException e) {
                x += 0;
            }
            if (coordinates[1].startsWith("~")) {
                coordinates[1] = coordinates[1].substring(1);
                y = initialLocation.getY();
            }
            try {
                y += Double.parseDouble(coordinates[1]);
            } catch (NumberFormatException e) {
                y += 0;
            }

            if (coordinates[2].startsWith("~")) {
                coordinates[2] = coordinates[2].substring(1);
                z = initialLocation.getZ();
            }
            try {
                z += Double.parseDouble(coordinates[2]);
            } catch (NumberFormatException e) {
                z += 0;
            }
            location.set(x, y, z);
        }
        return location;
    }

    /**
     * Finds all entities within a certain radius of the specified location.
     *
     * @param location the central location from which to search for nearby entities
     * @param radius   the radius around the location to search for entities
     * @return a list of entities within the specified radius of the given location
     */
    public static List<Entity> getNearbyEntities(Location location, double radius) {
        World world = location.getWorld();
        if (world == null) return new ArrayList<>(); // Safety check

        List<Entity> entities = new ArrayList<>();
        double radiusSquared = radius * radius;

        // Convert location to chunk coordinates
        int centerX = location.getBlockX() >> 4; // Divide by 16
        int centerZ = location.getBlockZ() >> 4;
        int chunkRadius = (int) Math.ceil(radius / 16.0); // Chunks to check in each direction

        // Iterate over chunks within the radius
        for (int x = centerX - chunkRadius; x <= centerX + chunkRadius; x++) {
            for (int z = centerZ - chunkRadius; z <= centerZ + chunkRadius; z++) {
                if (world.isChunkLoaded(x, z)) {
                    Chunk chunk = world.getChunkAt(x, z);
                    for (Entity entity : chunk.getEntities()) {
                        // Check if entity is within the bounding box first (faster than distance)
                        Location entityLoc = entity.getLocation();
                        double dx = Math.abs(entityLoc.getX() - location.getX());
                        double dy = Math.abs(entityLoc.getY() - location.getY());
                        double dz = Math.abs(entityLoc.getZ() - location.getZ());

                        if (dx <= radius && dy <= radius && dz <= radius) {
                            // Refine with spherical check
                            if (entityLoc.distanceSquared(location) <= radiusSquared) {
                                entities.add(entity);
                            }
                        }
                    }
                }
            }
        }
        return entities;
    }

    /**
     * Retrieves a list of all living entities within a specified radius around the given location.
     * Non-living entities are filtered out from the result.
     *
     * @param location the central location around which to find nearby living entities
     * @param radius   the radius around the location to search for living entities
     * @return a list of {@link LivingEntity} objects that are within the specified radius of the location
     */
    public static List<LivingEntity> getNearbyLivingEntities(Location location, double radius) {
        return getNearbyEntities(location, radius).stream()
                .filter(entity -> entity instanceof LivingEntity)
                .map(entity -> (LivingEntity) entity)
                .collect(Collectors.toList());
    }

}
