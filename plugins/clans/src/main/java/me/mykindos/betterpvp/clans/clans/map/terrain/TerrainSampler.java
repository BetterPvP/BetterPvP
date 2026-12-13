package me.mykindos.betterpvp.clans.clans.map.terrain;

import net.minecraft.world.level.material.MapColor;
import org.bukkit.ChunkSnapshot;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.function.ToIntFunction;

/**
 * Reads terrain into map columns: one live column at a time on the main thread, or a whole chunk snapshot off it.
 */
final class TerrainSampler {

    /** How far below the surface a resample will descend looking for a block that paints the map. */
    private static final int MAX_COLOUR_DESCENT = 64;

    /** A block's map colour id. Passed in so tests can sample without the server's block registry. */
    private final ToIntFunction<Material> colourOf;

    TerrainSampler(ToIntFunction<Material> colourOf) {
        this.colourOf = colourOf;
    }

    /**
     * Reads one column on the main thread, descending past blocks that do not paint the map.
     *
     * @return {@code {x, z, colourId, height}}
     */
    long[] sampleColumn(World world, int x, int z) {
        Block block = world.getHighestBlockAt(x, z, HeightMap.WORLD_SURFACE);
        int colour = colourOf.applyAsInt(block.getType());
        for (int steps = 0; colour == MapColor.NONE.id && steps < MAX_COLOUR_DESCENT
                && block.getY() > world.getMinHeight(); steps++) {
            block = world.getBlockAt(x, block.getY() - 1, z);
            colour = colourOf.applyAsInt(block.getType());
        }
        return new long[]{x, z, colour, block.getY()};
    }

    /**
     * Reads all 256 columns of a chunk snapshot off the main thread. Bounds are passed in rather than read from the
     * chunk, so this touches nothing live.
     */
    void readChunk(MapTerrainCache cache, ChunkSnapshot snapshot, int baseX, int baseZ, int minY, int maxY) {
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                final int x = baseX + localX;
                final int z = baseZ + localZ;
                if (!cache.inBounds(x, z)) {
                    continue;
                }

                // Height maps report the first empty slot, so the descent below also absorbs that off-by-one.
                int y = Math.min(snapshot.getHighestBlockYAt(localX, localZ), maxY - 1);
                if (y < minY) {
                    continue;
                }

                int colour = colourOf.applyAsInt(snapshot.getBlockType(localX, y, localZ));
                for (int steps = 0; colour == MapColor.NONE.id && steps < MAX_COLOUR_DESCENT && y > minY; steps++) {
                    y--;
                    final Material material = snapshot.getBlockType(localX, y, localZ);
                    colour = colourOf.applyAsInt(material);
                }
                cache.setColumn(x, z, colour, (short) y);
            }
        }
    }
}
