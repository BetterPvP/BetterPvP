package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.Getter;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.DatapointTypes;
import me.mykindos.betterpvp.datapoints.Region;
import org.jetbrains.annotations.Nullable;

/** The types of datapoints that the game reads, from the file that the build of our plugins writes, and the one for models. */
@Getter
@Singleton
class DatapointCatalog {

    private final List<DatapointType> types;

    @Inject
    DatapointCatalog() {
        try (Reader file = new InputStreamReader(DatapointCatalog.class.getResourceAsStream("/datapoint-types.json"), StandardCharsets.UTF_8)) {
            this.types = Stream.concat(DatapointTypes.read(file).stream(), Stream.of(PlacedModels.TYPE)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Optional<DatapointType> find(@Nullable String id) {
        return types.stream().filter(type -> type.getId().equals(id)).findAny();
    }

    /** The type of a saved datapoint. Empty when nothing in the game reads it. */
    Optional<DatapointType> of(Region region) {
        return types.stream().filter(type -> type.matches(SavedDatapoints.shapeOf(region), region.getName(), SavedDatapoints.tagsOf(region))).findFirst();
    }

    /** The type that a saved datapoint has the name of, whatever its shape is. */
    Optional<DatapointType> named(Region region) {
        return types.stream().filter(type -> type.isNamed(region.getName(), SavedDatapoints.tagsOf(region))).findFirst();
    }
}
