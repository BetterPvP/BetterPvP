package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    static Plots read(World world) {
        final Path file = world.getWorldPath().resolve(FILE);
        try {
            return Files.exists(file) ? GSON.fromJson(Files.readString(file), Plots.class) : new Plots();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void write(World world) {
        try {
            Files.createDirectories(world.getWorldPath());
            Files.writeString(world.getWorldPath().resolve(FILE), GSON.toJson(this));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Optional<Plot> find(String structure) {
        return plots.stream().filter(plot -> plot.getStructure().equals(structure)).findAny();
    }

    /** The way they stand in the world. */
    List<Plot> inRows() {
        return plots.stream().sorted(Comparator.comparingInt(Plot::getMinZ).thenComparingInt(Plot::getMinX)).toList();
    }

    boolean hasRoomFor(Plot plot) {
        return findNear(plot).isEmpty();
    }

    /** Moves a plot to where there is room, at the end of the structure's row, or in a new row behind the others. */
    Plot place(StructureSet set, Plot wanted) {
        final List<Plot> row = plots.stream().filter(plot -> set.rowOf(plot.getStructure()).equals(set.rowOf(wanted.getStructure()))).toList();
        final int minZ = row.stream().mapToInt(Plot::getMinZ).min()
                .orElseGet(() -> plots.stream().mapToInt(plot -> plot.getMaxZ() + GAP + 1).max().orElse(0));
        Plot placed = wanted.moveTo(row.stream().mapToInt(plot -> plot.getMaxX() + GAP + 1).max().orElse(0), minZ);
        // A deep plot can reach into the row behind
        for (Optional<Plot> near = findNear(placed); near.isPresent(); near = findNear(placed)) {
            placed = placed.moveTo(near.get().getMaxX() + GAP + 1, minZ);
        }
        return placed;
    }

    private Optional<Plot> findNear(Plot plot) {
        return plots.stream().filter(other -> other.isNear(plot, GAP)).max(Comparator.comparingInt(Plot::getMaxX));
    }
}
