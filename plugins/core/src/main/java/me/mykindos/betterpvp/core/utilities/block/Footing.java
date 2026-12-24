package me.mykindos.betterpvp.core.utilities.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * Where an entity stands: on solid ground, on a given block, in water or lava, or underground.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Footing {

    /**
     * Determines if the entity associated with the provided UUID is grounded.
     *
     * @param uuid the UUID of the entity to check, must not be null
     * @return {@code true} if the entity is grounded, otherwise {@code false}
     * @throws RuntimeException if the entity with the specified UUID does not exist
     */
    public static boolean isGrounded(UUID uuid) {
        Entity entity = Bukkit.getEntity(uuid);
        if (entity != null) {
            return isGrounded(entity);
        }

        throw new RuntimeException("Entity with UUID " + uuid + " does not exist");
    }

    /**
     * Determines if the specified entity is considered "grounded," meaning it is
     * in contact with the ground or a block. This method delegates to {@link #isGrounded(Entity, int)}
     * with the default number of blocks to check set to 1.
     *
     * @param ent the entity to check, must not be null
     * @return {@code true} if the entity is considered grounded, {@code false} otherwise
     */
    public static boolean isGrounded(Entity ent) {
        return isGrounded(ent, 1);
    }

    /**
     * Determines whether the specified entity is considered grounded within a certain number of blocks below it.
     * This takes into account whether the entity is a player or another type of entity.
     *
     * @param ent the entity to check, must not be null
     * @param numBlocks the number of blocks below the entity to check for ground support
     * @return {@code true} if the entity is considered grounded, otherwise {@code false}
     */
    public static boolean isGrounded(Entity ent, int numBlocks) {
        if (!(ent instanceof Player player)) {
            return ent.isOnGround();
        }

        final World world = player.getWorld();
        final BoundingBox reference = player.getBoundingBox();

        for (int i = 0; i < numBlocks; i++) {
            final BoundingBox collisionBox = reference.clone().shift(0, -0.1 - i, 0);
            Block block = new Location(world, reference.getMinX(), reference.getMinY() - 0.1 - i, reference.getMinZ()).getBlock();
            if (BlockKinds.solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                return true;
            }

            block = new Location(world, reference.getMinX(), reference.getMinY() - 0.1 - i, reference.getMaxZ()).getBlock();
            if (BlockKinds.solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                return true;
            }

            block = new Location(world, reference.getMaxX(), reference.getMinY() - 0.1 - i, reference.getMinZ()).getBlock();
            if (BlockKinds.solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                return true;
            }

        }

        final BoundingBox collisionBox = reference.clone().shift(0, -0.1, 0);
        Block block = new Location(world, reference.getMaxX(), reference.getMinY() - 0.1, reference.getMaxZ()).getBlock();
        return BlockKinds.solid(block) && BlockShapes.doesBoundingBoxCollide(collisionBox, block);

    }

    /**
     * Checks if the given entity is currently standing on a block of the specified material.
     *
     * @param ent the entity to check
     * @param material the material to compare with the block the entity is standing on
     * @return true if the entity is standing on a block of the specified material, false otherwise
     */
    public static boolean isStandingOn(Entity ent, Material material) {
        return isStandingOn(ent, material.name());
    }

    /**
     * Checks if the given entity is standing on a specific material (block type).
     * For players, the method utilizes the bounding box of the entity to perform a precise
     * grid-based check beneath their feet. For other entities, it only checks if the entity
     * is on the ground.
     *
     * @param ent The entity to check. This can be a player or any other entity.
     * @param material The name of the material (block type) to check for, case-insensitive.
     * @return true if the entity is standing on the specified material, or for other entities
     *         if they are on the ground; false otherwise.
     */
    public static boolean isStandingOn(Entity ent, String material) {
        if (!(ent instanceof Player player)) {
            return ent.isOnGround();
        }

        final World world = player.getWorld();
        final BoundingBox reference = player.getBoundingBox();

        // Create a thin slice below the player's feet to check for collision
        final BoundingBox collisionBox = reference.clone().shift(0, -0.05, 0);
        collisionBox.expand(0, 0.05, 0); // Make it a bit thicker downward so we catch slight variations

        // Define how many points to check along each axis
        final int checkPointsX = 3; // Check left, center, right
        final int checkPointsZ = 3; // Check front, center, back

        // Calculate step sizes for X and Z axes
        final double stepX = (reference.getMaxX() - reference.getMinX()) / (checkPointsX - 1);
        final double stepZ = (reference.getMaxZ() - reference.getMinZ()) / (checkPointsZ - 1);

        // Check a grid of points under the player's hitbox for more accurate detection
        for (int ix = 0; ix < checkPointsX; ix++) {
            for (int iz = 0; iz < checkPointsZ; iz++) {
                double x = reference.getMinX() + (stepX * ix);
                double z = reference.getMinZ() + (stepZ * iz);

                Block block = new Location(world, x, reference.getMinY() - 0.05, z).getBlock();
                if (block.getType().name().toLowerCase().contains(material.toLowerCase()) &&
                        BlockShapes.doesBoundingBoxCollide(collisionBox, block)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Determines if the specified entity is currently in a liquid. Liquid is
     * considered to be water, lava, or a bubble column.
     *
     * @param ent the entity to check, must not be null
     * @return {@code true} if the entity is in water, lava, or a bubble column;
     *         {@code false} otherwise
     */
    public static boolean isInLiquid(Entity ent) {
        if (ent instanceof Player player) {
            return isInWater(player) || isInLava(player) || ent.isInBubbleColumn();
        } else {
            return ent.isInWater() || ent.isInLava() || ent.isInBubbleColumn();
        }
    }

    /**
     * Determines if the specified livingEntity is currently in water.
     *
     * This method checks if the livingEntity is submerged in water, swimming,
     * or standing in a block that is waterlogged.
     *
     * @param livingEntity the livingEntity to check, must not be null
     * @return {@code true} if the livingEntity is in water, swimming, or in a waterlogged block; {@code false} otherwise
     */
    public static boolean isInWater(LivingEntity livingEntity) {
        Block block = livingEntity.getLocation().getBlock();

        return BlockKinds.isWater(block) || livingEntity.isSwimming() || (block.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged());
    }

    /**
     * Checks if the specified player is currently standing in lava.
     *
     * @param player the player to check, must not be null
     * @return {@code true} if the player is in lava, otherwise {@code false}
     */
    public static boolean isInLava(Player player) {

        return player.getLocation().getBlock().getType() == Material.LAVA;
    }

    /**
     * Scans a {@code (2*radius+1)^3} cube around {@code center} and returns {@code true}
     * if the fraction of stone-based blocks is at least {@code threshold}.
     *
     * @param center    the center location, must not be null
     * @param radius    the scan radius (half-extent per axis)
     * @param threshold the minimum fraction of stone-based blocks required (0.0–1.0)
     * @return {@code true} if the stone-based fraction meets the threshold
     */
    public static boolean isUnderground(Location center, int radius, double threshold) {
        int total = 0;
        int stoneCount = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block block = center.getWorld().getBlockAt(
                            center.getBlockX() + dx,
                            center.getBlockY() + dy,
                            center.getBlockZ() + dz);
                    total++;
                    if (BlockKinds.isStoneBased(block.getType())) {
                        stoneCount++;
                    }
                }
            }
        }
        if (total == 0) return false;
        return (double) stoneCount / total >= threshold;
    }

    /**
     * Convenience overload that checks whether a location is underground using
     * a radius of 2 and a threshold of 0.55 (55% of the surrounding volume must be stone-based).
     *
     * @param center the center location, must not be null
     * @return {@code true} if the location is considered underground
     */
    public static boolean isUnderground(Location center) {
        return isUnderground(center, 3, 0.35);
    }

    /**
     * The height closest to {@code y} somebody can stand at in the column at {@code x}, {@code z}: a solid block with
     * two free blocks above it. Liquid does not count as free. The lower one wins a tie, so neither a roof nor a cave
     * is picked over the ground.
     */
    public static OptionalInt standingHeight(World world, int x, int y, int z, int down, int up) {
        OptionalInt feet = OptionalInt.empty();
        for (int floorY = y - down; floorY <= y + up; floorY++) {
            final Block floor = world.getBlockAt(x, floorY, z);
            if (floor.isSolid() && isOpen(floor.getRelative(0, 1, 0)) && isOpen(floor.getRelative(0, 2, 0))
                    && (feet.isEmpty() || Math.abs(floorY + 1 - y) < Math.abs(feet.getAsInt() - y))) {
                feet = OptionalInt.of(floorY + 1);
            }
        }
        return feet;
    }

    private static boolean isOpen(Block block) {
        return block.isPassable() && !block.isLiquid();
    }
}
