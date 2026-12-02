package me.mykindos.betterpvp.core.utilities.block;

import com.google.common.base.Preconditions;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.util.BlockIterator;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Optional;
import java.util.function.Predicate;

/** Where blocks are and what they collide with: neighbours, cubes and spheres around a point, and collision boxes. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockShapes {

    /**
     * Scans a cubic region centered at the specified location, with the given radii, to find a block that matches the provided predicate.
     *
     * @param center the center location for the scan, must not be null
     * @param radiusX the radius along the X-axis to scan, must be greater than 0
     * @param radiusY the radius along the Y-axis to scan, must be greater than 0
     * @param radiusZ the radius along the Z-axis to scan, must be greater than 0
     * @param predicate the condition to test blocks against within the specified region
     * @return an {@code Optional} containing the first block that satisfies the predicate, or {@code Optional.empty()} if no matching block is found
     */
    public static Optional<Block> scanCube(@NotNull final Location center, int radiusX, int radiusY, int radiusZ, Predicate<Block> predicate) {
        Preconditions.checkArgument(radiusX > 0, "Radius must be greater than 0");
        Preconditions.checkArgument(radiusY > 0, "Radius must be greater than 0");
        Preconditions.checkArgument(radiusZ > 0, "Radius must be greater than 0");
        for (int x = -radiusX; x <= radiusX; x++) {
            for (int y = -radiusY; y <= radiusY; y++) {
                for (int z = -radiusZ; z <= radiusZ; z++) {
                    final Location location = center.clone().add(x, y, z);
                    if (predicate.test(location.getBlock())) {
                        return Optional.of(location.getBlock());
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Retrieves all bounding boxes associated with the given block. The bounding boxes
     * represent the shape of the block's collision area, adjusted for the block's location in the world.
     *
     * @param block the block whose bounding boxes are being retrieved, must not be null
     * @return a collection of bounding boxes representing the block's collision shape
     */
    public static Collection<BoundingBox> getBoundingBoxes(final Block block) {
        return block.getCollisionShape().getBoundingBoxes().stream().map(boundingBox -> {
            final Vector min = boundingBox.getMin().add(block.getLocation().toVector());
            final Vector max = boundingBox.getMax().add(block.getLocation().toVector());
            return BoundingBox.of(min, max);
        }).toList();
    }

    /**
     * Determines if a given bounding box collides with any of the bounding boxes of a specified block.
     *
     * @param boundingBox The bounding box to check for collisions, must not be null.
     * @param block The block whose bounding boxes will be checked for collision with the provided bounding box.
     * @return {@code true} if the provided bounding box collides with any bounding box of the block, otherwise {@code false}.
     */
    public static boolean doesBoundingBoxCollide(final BoundingBox boundingBox, final Block block) {
        final Collection<BoundingBox> boundingBoxes = getBoundingBoxes(block);
        for (final BoundingBox box : boundingBoxes) {
            if (box.overlaps(boundingBox)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Retrieves the target block that the player is looking at within a specified range.
     * The method iterates through the blocks in the player's line of sight and returns
     * the first non-air block it encounters.
     *
     * @param p the player whose line of sight is being traced, must not be null
     * @param range the maximum distance to search along the player's line of sight
     * @return the first non-air block within the specified range in the player's line of sight,
     *         or the last block in the line of sight if no solid block is found
     */
    public static final Block getTarget(Player p, int range) {
        BlockIterator iter = new BlockIterator(p, range);
        Block lastBlock = iter.next();
        while (iter.hasNext()) {
            lastBlock = iter.next();
            if (lastBlock.getType() == Material.AIR) {
                continue;
            }
            break;
        }
        return lastBlock;
    }

    /**
     * Retrieves the block located directly beneath the given location by lowering its Y-coordinate by 1.
     *
     * @param location the location from which to find the block underneath, must not be null
     * @return the block located directly below the specified location
     */
    public static Block getBlockUnder(Location location) {
        location.setY(location.getY() - 1);

        return location.getBlock();
    }

    /**
     * Retrieves all surrounding blocks of the specified block. If diagonals are included,
     * all adjacent blocks in a 3x3x3 cube around the block are returned. If diagonals
     * are excluded, only the directly adjacent blocks (up, down, north, south, east, west) are returned.
     *
     * @param block the base block for which the surrounding blocks are to be retrieved
     * @param diagonals a boolean indicating whether diagonal blocks should be included
     * @return an ArrayList containing the surrounding blocks
     */
    public static ArrayList<Block> getSurrounding(Block block, boolean diagonals) {
        ArrayList<Block> blocks = new ArrayList<>();
        if (diagonals) {
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        if ((x != 0) || (y != 0) || (z != 0)) {
                            blocks.add(block.getRelative(x, y, z));
                        }
                    }
                }
            }
        } else {
            blocks.add(block.getRelative(BlockFace.UP));
            blocks.add(block.getRelative(BlockFace.DOWN));
            blocks.add(block.getRelative(BlockFace.NORTH));
            blocks.add(block.getRelative(BlockFace.SOUTH));
            blocks.add(block.getRelative(BlockFace.EAST));
            blocks.add(block.getRelative(BlockFace.WEST));
        }
        return blocks;
    }

    /**
     * Retrieves all blocks within a specified radius around a given location, considering the distance to each block.
     * The method utilizes a maximum height limit for the search to constrain the vertical range.
     *
     * @param loc the central location from which the radius is calculated, must not be null
     * @param dR the radius within which blocks are searched, must be greater than 0
     * @return a map of blocks within the radius and their corresponding normalized proximity values,
     *         where closer blocks have higher proximity values
     */
    public static HashMap<Block, Double> getInRadius(Location loc, double dR) {
        return getInRadius(loc, dR, 999.0D);
    }

    /**
     * Gets all blocks within a specified radius around a given location, considering a height limit.
     * Each block is mapped to a weight value based on its distance from the center location.
     * The farther the block is from the center, the lower its weight.
     *
     * @param loc the central location from which to calculate the radius, must not be null
     * @param dR the radius within which blocks will be considered
     * @param heightLimit the maximum absolute height above or below the central location to include blocks
     * @return a HashMap where the keys are the blocks within the radius, and the values are their respective weights
     */
    public static HashMap<Block, Double> getInRadius(Location loc, double dR, double heightLimit) {
        HashMap<Block, Double> blockList = new HashMap<Block, Double>();
        int iR = (int) dR + 1;

        for (int x = -iR; x <= iR; x++) {
            for (int z = -iR; z <= iR; z++) {
                for (int y = -iR; y <= iR; y++) {

                    if (Math.abs(y) <= heightLimit) {
                        Block curBlock = loc.getWorld().getBlockAt((int) (loc.getX() + x), (int) (loc.getY() + y), (int) (loc.getZ() + z));

                        double offset = UtilMath.offset(loc, curBlock.getLocation().add(0.5D, 0.5D, 0.5D));

                        if (offset <= dR) {
                            blockList.put(curBlock, 1.0D - offset / dR);
                        }
                    }
                }
            }
        }
        return blockList;
    }

    /**
     * Retrieves all blocks within a specified radius around a given block and calculates the normalized distance
     * of each block from the center block as a value between 0.0 and 1.0.
     *
     * @param block the central block from which the radius is calculated, must not be null
     * @param dR the radius within which blocks will be included, must be greater than or equal to 0
     * @return a map containing blocks within the radius as keys and their normalized distances (1.0 - distance/radius) as values
     */
    public static HashMap<Block, Double> getInRadius(Block block, double dR) {
        HashMap<Block, Double> blockList = new HashMap<Block, Double>();
        int iR = (int) dR + 1;
        for (int x = -iR; x <= iR; x++) {
            for (int z = -iR; z <= iR; z++) {
                for (int y = -iR; y <= iR; y++) {
                    Block curBlock = block.getRelative(x, y, z);

                    double offset = UtilMath.offset(block.getLocation(), curBlock.getLocation());
                    if (offset <= dR) {
                        blockList.put(curBlock, 1.0D - offset / dR);
                    }
                }
            }
        }
        return blockList;
    }
}
