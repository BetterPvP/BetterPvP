package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.Value;
import org.bukkit.World;

/** The plots of a structure world. They are in a file in the world's folder, so they are saved and copied with it. */
@Value
class Plots {

    static final int GAP = 8;
    private static final String FILE = "plots.json";
    private static final Gson GSON = new Gson();

    /** The version of each asset that the plots are up to date with. */
    Map<String, String> versions = new TreeMap<>();
    List<Plot> plots = new ArrayList<>();

    static Plots read(World world) throws IOException {
        final Path file = world.getWorldPath().resolve(FILE);
        return Files.exists(file) ? GSON.fromJson(Files.readString(file), Plots.class) : new Plots();
    }

    void write(World world) throws IOException {
        Files.writeString(world.getWorldPath().resolve(FILE), GSON.toJson(this));
    }

    boolean has(String structure) {
        return plots.stream().anyMatch(plot -> plot.getStructure().equals(structure));
    }

    /** Where there is room for a structure, at the end of the structure's row, or in a new row behind the others. */
    Plot place(StructureSet set, String structure, String asset, int minY, int width, int height, int length) {
        final List<Plot> row = plots.stream().filter(plot -> set.rowOf(plot.getStructure()).equals(set.rowOf(structure))).toList();
        final int minZ = row.stream().mapToInt(Plot::getMinZ).min()
                .orElseGet(() -> plots.stream().mapToInt(plot -> plot.getMaxZ() + GAP + 1).max().orElse(0));
        int minX = row.stream().mapToInt(plot -> plot.getMaxX() + GAP + 1).max().orElse(0);
        while (true) {
            final Plot plot = new Plot(structure, asset, minX, minY, minZ, minX + width - 1, minY + height - 1, minZ + length - 1);
            // A deep plot can reach into the row behind
            final Plot near = plots.stream().filter(other -> other.isNear(plot, GAP)).max(Comparator.comparingInt(Plot::getMaxX)).orElse(null);
            if (near == null) {
                return plot;
            }
            minX = near.getMaxX() + GAP + 1;
        }
    }
}
