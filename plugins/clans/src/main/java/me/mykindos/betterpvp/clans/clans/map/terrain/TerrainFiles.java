package me.mykindos.betterpvp.clans.clans.map.terrain;

import lombok.AccessLevel;
import lombok.CustomLog;
import lombok.NoArgsConstructor;
import org.bukkit.World;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * A world's map terrain on disk, in {@code data/bpvp_map.dat} inside the world folder.
 */
@CustomLog
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class TerrainFiles {

    private static final int MAGIC = 0x42_50_4D_50; // "BPMP"
    private static final int VERSION = 2;
    private static final String DATA_FILE = "bpvp_map.dat";

    static File dataFile(World world) {
        return new File(new File(world.getWorldFolder(), "data"), DATA_FILE);
    }

    /**
     * Terrain is written as two raw blocks, colours then heights, through a deflater. A world's worth of terrain is a
     * couple of megabytes on disk and loads with a single {@code readFully} per block.
     */
    static void save(World world, MapTerrainCache cache) {
        final File file = dataFile(world);
        final File parent = file.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            log.error("Failed to create map data directory for '{}'", world.getName()).submit();
            return;
        }

        final int columns = cache.columnCount();
        final byte[] colours = new byte[columns];
        System.arraycopy(cache.colorArray(), 0, colours, 0, columns);
        final ByteBuffer heights = ByteBuffer.allocate(columns * 2);
        heights.asShortBuffer().put(cache.heightArray(), 0, columns);

        try (DataOutputStream out = new DataOutputStream(
                new DeflaterOutputStream(new BufferedOutputStream(new FileOutputStream(file))))) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeInt(cache.getRadius());
            out.writeInt(columns);
            out.write(colours);
            out.write(heights.array());
        } catch (IOException exception) {
            log.error("Failed to save map data for '{}'", world.getName(), exception).submit();
        }
    }

    static boolean load(World world, MapTerrainCache cache) {
        final File file = dataFile(world);
        if (!file.exists()) {
            return false;
        }

        try (DataInputStream in = new DataInputStream(
                new InflaterInputStream(new BufferedInputStream(new FileInputStream(file))))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION) {
                log.warn("Ignoring map data for '{}' with an unrecognised format", world.getName()).submit();
                return false;
            }
            final int radius = in.readInt();
            final int columns = in.readInt();
            if (radius != cache.getRadius() || columns != cache.columnCount()) {
                log.warn("Ignoring map data for '{}': saved radius {} does not match configured {}",
                        world.getName(), radius, cache.getRadius()).submit();
                return false;
            }

            in.readFully(cache.colorArray(), 0, columns);
            final byte[] heights = new byte[columns * 2];
            in.readFully(heights);
            ByteBuffer.wrap(heights).asShortBuffer().get(cache.heightArray(), 0, columns);
            return true;
        } catch (IOException exception) {
            log.error("Failed to load map data for '{}'", world.getName(), exception).submit();
            return false;
        }
    }
}
