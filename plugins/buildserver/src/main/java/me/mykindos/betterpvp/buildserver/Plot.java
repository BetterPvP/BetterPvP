package me.mykindos.betterpvp.buildserver;

import lombok.Value;
import lombok.With;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import org.jetbrains.annotations.Nullable;

/** Where a structure stands in the world of its set. Everything in the box belongs to the structure, both corners included. */
@Value
class Plot {

    /** In place of a hash when something else was published over a plot with changes. */
    static final String OUTDATED = "outdated";

    /** The structure's file without its ending, such as {@code camps/great_hall_1}. */
    String structure;
    /** What the structure is published in, such as {@code camps/great_hall}. */
    String asset;
    int minX;
    int minY;
    int minZ;
    int maxX;
    int maxY;
    int maxZ;
    /** The hash of the plot when it last held what is published. Null when the structure never was. */
    @With
    @Nullable String published;
    /** The hash of the file that was published then. Another file in a newer version was published from somewhere else. */
    @With
    @Nullable String file;

    /** The same box somewhere else. */
    Plot moveTo(int x, int z) {
        return new Plot(structure, asset, x, minY, z, x + maxX - minX, maxY, z + maxZ - minZ, published, file);
    }

    /** With one side further out, or further in. */
    Plot grow(ResizePlot.Side side, int amount) {
        return new Plot(structure, asset,
                side == ResizePlot.Side.WEST ? minX - amount : minX,
                side == ResizePlot.Side.DOWN ? minY - amount : minY,
                side == ResizePlot.Side.NORTH ? minZ - amount : minZ,
                side == ResizePlot.Side.EAST ? maxX + amount : maxX,
                side == ResizePlot.Side.UP ? maxY + amount : maxY,
                side == ResizePlot.Side.SOUTH ? maxZ + amount : maxZ, published, file);
    }

    boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    /** The name of its file in the asset. */
    String fileName() {
        return structure.substring(structure.lastIndexOf('/') + 1) + StructureWorlds.FILE_END;
    }

    /** Whether there are fewer blocks between two plots than the gap, whatever their heights. */
    boolean isNear(Plot other, int gap) {
        return minX <= other.maxX + gap && other.minX <= maxX + gap && minZ <= other.maxZ + gap && other.minZ <= maxZ + gap;
    }
}
