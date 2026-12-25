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

    /** Adds datapoints to a world that nobody is in, since Mapper only reads the file when someone starts to edit. */
    static void addDatapoints(World world, List<Region> datapoints) throws IOException {
        if (datapoints.isEmpty()) {
            return;
        }
        final Path file = world.getWorldPath().resolve(DATAPOINTS);
        // Mapper takes a file that it can't read for one without datapoints, which would drop them all
        datapointsIn(world.getWorldPath());
        final JsonExportStrategy json = new JsonExportStrategy();
        final RegionCollection all = json.read(file.toFile());
        all.forEach(datapoint -> datapoint.setWorld(world));
        all.addAll(datapoints);
        Files.createDirectories(world.getWorldPath());
        final Path written = world.getWorldPath().resolve("new-" + DATAPOINTS);
        if (!json.export(all, written.toFile())) {
            throw new IOException("Mapper could not write " + written);
        }
        Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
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
