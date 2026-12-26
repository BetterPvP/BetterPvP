package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.UncheckedIOException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoints.DatapointFiles;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.World;

/** The datapoints in the folder of a world, and what that folder says the world is. */
@UtilityClass
class BuildDatapoints {

    private static final String GAME_MODE = "gameMode";

    /** Every datapoint of a world, as last saved. Fails when one can't be read, since writing the rest back would drop it. */
    static List<Region> allDatapoints(World world) {
        try {
            final List<Region> all = DatapointFiles.readAll(world.getWorldPath());
            all.forEach(datapoint -> datapoint.setWorld(world));
            return all;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the datapoints of " + world.getKey(), e);
        }
    }

    /** Adds datapoints to a world. */
    static void addDatapoints(World world, List<Region> datapoints) throws IOException {
        final List<Region> all = allDatapoints(world);
        if (all.addAll(datapoints)) {
            DatapointFiles.write(world.getWorldPath(), all);
        }
    }

    /** Removes the datapoints of a plot. */
    static void removeDatapoints(World world, Plot plot) throws IOException {
        final List<Region> all = allDatapoints(world);
        if (all.removeAll(PlotReader.inside(world, plot, all))) {
            DatapointFiles.write(world.getWorldPath(), all);
        }
    }

    /** Game servers ignore the datapoints of a world whose game mode is Build, so a world that goes live loses it. */
    static void finish(Path world) throws IOException {
        final Path file = world.resolve(DatapointFiles.METADATA);
        if (Files.notExists(file)) {
            return;
        }
        final JsonObject metadata = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        final JsonElement gameMode = metadata.get(GAME_MODE);
        if (gameMode != null && gameMode.isJsonPrimitive() && gameMode.getAsString().equalsIgnoreCase("Build")) {
            metadata.remove(GAME_MODE);
            Files.writeString(file, metadata.toString());
        }
    }
}
