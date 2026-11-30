package me.mykindos.betterpvp.core.utilities.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import java.util.UUID;

/**
 * Whether an entity is standing on something solid.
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
}
