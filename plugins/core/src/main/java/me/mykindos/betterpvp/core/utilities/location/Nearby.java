package me.mykindos.betterpvp.core.utilities.location;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Entities within a radius of a location, searched through the loaded chunks around it.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Nearby {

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
