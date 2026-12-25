package me.mykindos.betterpvp.buildserver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.brauw.mapper.export.JsonExportStrategy;
import dev.brauw.mapper.export.model.RegionCollection;
import dev.brauw.mapper.region.Region;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
    static void addDatapoints(World world, List<Region> datapoints) {
        if (datapoints.isEmpty()) {
            return;
        }
        final File file = world.getWorldPath().resolve(DATAPOINTS).toFile();
        final JsonExportStrategy json = new JsonExportStrategy();
        final RegionCollection all = json.read(file);
        all.forEach(datapoint -> datapoint.setWorld(world));
        all.addAll(datapoints);
        if (!json.export(all, file)) {
            throw new IllegalStateException("Mapper could not write " + file);
        }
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
