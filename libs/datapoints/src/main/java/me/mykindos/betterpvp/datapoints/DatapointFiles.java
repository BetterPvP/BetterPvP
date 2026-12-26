package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.DeserializationProblemHandler;
import com.fasterxml.jackson.databind.module.SimpleModule;
import lombok.experimental.UtilityClass;
import org.bukkit.Location;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Reads and writes the files in the folder of a world that hold its datapoints and what it is. */
@UtilityClass
public class DatapointFiles {

    public static final String DATAPOINTS = "dataPoints.json";
    public static final String METADATA = "metadata.json";

    private static final Logger LOGGER = LoggerFactory.getLogger(DatapointFiles.class);
    private static final TypeReference<List<Region>> REGIONS = new TypeReference<>() {
    };
    /** Refuses whatever it doesn't know, because writing the file again would lose it. */
    private static final ObjectMapper STRICT = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .registerModule(new SimpleModule()
                    .addDeserializer(Location.class, new LocationReader())
                    .addSerializer(Location.class, new LocationWriter()));
    private static final ObjectMapper LENIENT = STRICT.copy()
            // A shape from a newer version becomes null, so it doesn't take the other datapoints with it
            .disable(DeserializationFeature.FAIL_ON_INVALID_SUBTYPE)
            .addHandler(new UnknownFields());

    /**
     * Reads datapoints to use them. A shape or a field that this version doesn't know is left out, with a warning.
     *
     * @return the datapoints, without a world
     * @throws IOException when the file is broken
     */
    public static List<Region> read(InputStream file) throws IOException {
        final List<Region> datapoints = parse(LENIENT, file);
        final int all = datapoints.size();
        datapoints.removeIf(Objects::isNull);
        if (datapoints.size() < all) {
            LOGGER.warn("Left out {} datapoints with an unknown shape", all - datapoints.size());
        }
        return datapoints;
    }

    /**
     * Reads the datapoints of a world to change them and write them back.
     *
     * @param world the folder of the world
     * @return the datapoints, without a world. None when there is no file
     * @throws IOException when the file is broken or has something that writing it again would lose
     */
    public static List<Region> readAll(Path world) throws IOException {
        final Path file = world.resolve(DATAPOINTS);
        if (Files.notExists(file)) {
            return new ArrayList<>();
        }
        try (InputStream content = Files.newInputStream(file)) {
            final List<Region> datapoints = parse(STRICT, content);
            if (datapoints.stream().anyMatch(datapoint -> datapoint == null || datapoint.getName() == null)) {
                throw new IOException("There is a datapoint without a name");
            }
            return datapoints;
        }
    }

    private static List<Region> parse(ObjectMapper json, InputStream file) throws IOException {
        final List<Region> datapoints = json.readValue(file, REGIONS);
        if (datapoints == null) {
            throw new IOException("There is no list of datapoints");
        }
        return datapoints;
    }

    /**
     * Replaces the datapoints of a world. The old file stays when this fails.
     *
     * @param world the folder of the world
     */
    public static void write(Path world, List<Region> datapoints) throws IOException {
        Files.createDirectories(world);
        final Path written = world.resolve("new-" + DATAPOINTS);
        STRICT.writerFor(REGIONS).writeValue(written.toFile(), datapoints);
        Files.move(written, world.resolve(DATAPOINTS), StandardCopyOption.REPLACE_EXISTING);
    }

    /** @throws IOException when the file is broken */
    public static MapMetadata readMetadata(InputStream file) throws IOException {
        return LENIENT.readValue(file, MapMetadata.class);
    }

    private static final class UnknownFields extends DeserializationProblemHandler {

        @Override
        public boolean handleUnknownProperty(DeserializationContext context, JsonParser parser, JsonDeserializer<?> reader,
                                             Object target, String field) throws IOException {
            LOGGER.warn("Left out the unknown field {}", field);
            parser.skipChildren();
            return true;
        }
    }

    private static final class LocationReader extends JsonDeserializer<Location> {

        @Override
        public Location deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            final JsonNode at = context.readTree(parser);
            return new Location(null, number(context, at, "x"), number(context, at, "y"), number(context, at, "z"),
                    at.has("yaw") ? (float) number(context, at, "yaw") : 0, at.has("pitch") ? (float) number(context, at, "pitch") : 0);
        }

        /** Jackson turns text and null into 0, which would move the datapoint. */
        private static double number(DeserializationContext context, JsonNode at, String field) throws IOException {
            final JsonNode number = at.path(field);
            if (!number.isNumber()) {
                return context.reportInputMismatch(Location.class, "%s is not a number", field);
            }
            return number.asDouble();
        }
    }

    /** Only a point of a path has its direction here, since a perspective has fields of its own as well. */
    private static final class LocationWriter extends JsonSerializer<Location> {

        @Override
        public void serialize(Location at, JsonGenerator json, SerializerProvider serializers) throws IOException {
            json.writeStartObject();
            json.writeNumberField("x", at.getX());
            json.writeNumberField("y", at.getY());
            json.writeNumberField("z", at.getZ());
            if (at.getYaw() != 0) {
                json.writeNumberField("yaw", at.getYaw());
            }
            if (at.getPitch() != 0) {
                json.writeNumberField("pitch", at.getPitch());
            }
            json.writeEndObject();
        }
    }
}
