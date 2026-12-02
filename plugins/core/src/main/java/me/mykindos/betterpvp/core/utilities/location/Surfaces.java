package me.mykindos.betterpvp.core.utilities.location;

import com.google.common.base.Preconditions;
import com.google.common.base.Predicate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Finding the solid surface nearest a location, above or below it.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Surfaces {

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
}
