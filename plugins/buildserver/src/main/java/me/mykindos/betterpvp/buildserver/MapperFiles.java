package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.brauw.mapper.export.JsonExportStrategy;
import dev.brauw.mapper.export.model.RegionCollection;
import dev.brauw.mapper.region.Region;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.bukkit.World;

/** The files Mapper keeps in the folder of a world. */
@UtilityClass
class MapperFiles {

    private static final String DATAPOINTS = "dataPoints.json";
    private static final String METADATA = "metadata.json";
    private static final String GAME_MODE = "gameMode";

    /** The names of the datapoints that have a direction, as Mapper last saved them. Places take no other kind. */
    static Set<String> datapointsIn(Path world) throws IOException {
        final Path file = world.resolve(DATAPOINTS);
        final Set<String> names = new HashSet<>();
        if (Files.exists(file)) {
            for (JsonElement datapoint : JsonParser.parseString(Files.readString(file)).getAsJsonArray()) {
                final JsonObject fields = datapoint.getAsJsonObject();
                if (fields.get("@ctype").getAsString().equals("PerspectiveRegion")) {
                    names.add(fields.get("name").getAsString().toLowerCase(Locale.ROOT));
                }
            }
        }
        return names;
    }

    /** The tags of all datapoints together. */
    static Stream<String> tagsIn(Path world) throws IOException {
        final Path file = world.resolve(DATAPOINTS);
        return Files.notExists(file) ? Stream.empty() : JsonParser.parseString(Files.readString(file)).getAsJsonArray().asList().stream()
                .map(datapoint -> datapoint.getAsJsonObject().getAsJsonObject("options")).filter(options -> options != null && options.has("tags"))
                .flatMap(options -> options.getAsJsonArray("tags").asList().stream()).map(JsonElement::getAsString);
    }

    /** Every datapoint of a world, as Mapper last saved them. */
    static List<Region> allDatapoints(World world) {
        final RegionCollection all = new JsonExportStrategy().read(world.getWorldPath().resolve(DATAPOINTS).toFile());
        all.forEach(datapoint -> datapoint.setWorld(world));
        return all;
    }

    /** Adds datapoints to a world that nobody is in, since Mapper only reads the file when someone starts to edit. */
    static void addDatapoints(World world, List<Region> datapoints) throws IOException {
        final List<Region> all = readableDatapoints(world);
        if (all.addAll(datapoints)) {
            write(world, all);
        }
    }

    /** Removes the datapoints of a plot from a world that nobody is in. */
    static void removeDatapoints(World world, Plot plot) throws IOException {
        final List<Region> all = readableDatapoints(world);
        if (all.removeAll(PlotReader.inside(world, plot, all))) {
            write(world, all);
        }
    }

    /** Mapper leaves out what it can't read, which can be the whole file. Writing the rest back would drop it. */
    static List<Region> readableDatapoints(World world) throws IOException {
        final Path file = world.getWorldPath().resolve(DATAPOINTS);
        final int saved = Files.exists(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonArray().size() : 0;
        final List<Region> datapoints = allDatapoints(world);
        if (datapoints.size() != saved) {
            throw new IOException("Mapper can only read " + datapoints.size() + " of the " + saved + " datapoints in " + file);
        }
        return datapoints;
    }

    static void write(World world, List<Region> datapoints) throws IOException {
        Files.createDirectories(world.getWorldPath());
        final Path written = world.getWorldPath().resolve("new-" + DATAPOINTS);
        if (datapoints.isEmpty()) {
            // Mapper refuses to write none
            Files.writeString(written, "[]");
        } else if (!new JsonExportStrategy().export(datapoints, written.toFile())) {
            throw new IOException("Mapper could not write " + written);
        }
        Files.move(written, world.getWorldPath().resolve(DATAPOINTS), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Game servers ignore the datapoints of a world whose game mode is Build, so a world that goes live loses it. */
    static void finish(Path world) throws IOException {
        final Path file = world.resolve(METADATA);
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
