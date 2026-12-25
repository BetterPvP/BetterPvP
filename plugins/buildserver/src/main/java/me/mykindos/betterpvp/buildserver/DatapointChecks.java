package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.region.Region;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.Value;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

/** Says what is wrong with a datapoint. The mod checks the same while someone fills it in, but this can't be changed by them. */
@Singleton
class DatapointChecks {

    private static final int MOST_POSITIONS = 1000;
    private static final int MOST_PROPERTIES = 100;
    private static final double FURTHEST = 30_000_000;
    /** No control characters, since a name or a value is one line. */
    private static final Pattern NAME = Pattern.compile("[^\\p{C}]{0,63}[^\\p{C}\\s]");
    private static final Pattern KEY = Pattern.compile("[^\\p{C}\\s:]{1,64}");
    private static final Pattern VALUE = Pattern.compile("[^\\p{C}]{0,256}");

    private final DatapointCatalog catalog;
    private final PropertyValues values;

    @Inject
    DatapointChecks(DatapointCatalog catalog, PropertyValues values) {
        this.catalog = catalog;
        this.values = values;
    }

    /** Whether every field is there and makes sense, whatever it means. */
    boolean isReadable(@Nullable Datapoint datapoint) {
        return datapoint != null && datapoint.getShape() != null && datapoint.getPositions() != null && datapoint.getProperties() != null
                && datapoint.getPositions().size() <= MOST_POSITIONS && datapoint.getProperties().size() <= MOST_PROPERTIES
                && fits(datapoint.getShape(), datapoint.getPositions().size())
                && datapoint.getPositions().stream().allMatch(at -> at != null && Stream.of(at.getX(), at.getY(), at.getZ()).allMatch(DatapointChecks::isInWorld))
                && Float.isFinite(datapoint.getYaw()) && Float.isFinite(datapoint.getPitch())
                && datapoint.getProperties().entrySet().stream().allMatch(property -> property.getKey() != null && property.getValue() != null);
    }

    private static boolean fits(Shape shape, int positions) {
        return switch (shape) {
            case POINT, PERSPECTIVE -> positions == 1;
            case BOX -> positions == 2;
            case POLYGON -> positions >= 2 && positions % 2 == 0;
            case PATH -> positions >= 2;
        };
    }

    private static boolean isInWorld(double coordinate) {
        return Math.abs(coordinate) <= FURTHEST;
    }

    /**
     * What keeps a datapoint from being saved. A value that was already there is never wrong, so that something else about an
     * old datapoint can change.
     *
     * @param old the one it replaces
     * @param others the other datapoints of the world
     */
    Optional<Problem> find(Datapoint datapoint, @Nullable Region old, List<Region> others) {
        final DatapointType type = catalog.find(datapoint.getType()).orElse(null);
        if (type == null && (datapoint.getType() != null || datapoint.getName() == null
                || !NAME.matcher(datapoint.getName()).matches() && (old == null || !old.getName().equals(datapoint.getName())))) {
            return Optional.of(new Problem(null, message("name")));
        }
        if (type != null && !type.getShapes().contains(datapoint.getShape())) {
            return Optional.of(new Problem(null, message("shape", type.getName())));
        }
        final Map<String, String> before = old == null ? Map.of() : SavedDatapoints.propertiesOf(old, type != null && catalog.of(old).filter(type::equals).isPresent() ? type : null);
        final Optional<Problem> written = datapoint.getProperties().entrySet().stream()
                .filter(property -> !property.getValue().equals(before.get(property.getKey())))
                .filter(property -> !KEY.matcher(property.getKey()).matches() || !VALUE.matcher(property.getValue()).matches())
                .map(property -> new Problem(property.getKey(), message("value", property.getKey()))).findFirst();
        if (written.isPresent() || type == null) {
            return written;
        }
        return type.getProperties().stream()
                .flatMap(property -> check(datapoint, type, property, before.get(property.getKey()), others).stream()
                        .map(message -> new Problem(property.getKey(), message)))
                .findFirst();
    }

    /** The first property that a saved datapoint can't do without and doesn't have. */
    Optional<Component> missingIn(Region region) {
        return catalog.of(region).flatMap(type -> {
            final Datapoint datapoint = SavedDatapoints.tidy(SavedDatapoints.read(region, type), type);
            return type.getProperties().stream().filter(property -> isMissing(datapoint, property)).findFirst()
                    .map(property -> Component.text(type.getName() + ": " + property.getName()));
        });
    }

    private static boolean isMissing(Datapoint datapoint, DatapointProperty property) {
        return property.isRequired() && isMeant(datapoint, property) && !datapoint.getProperties().containsKey(property.getKey());
    }

    private Optional<Component> check(Datapoint datapoint, DatapointType type, DatapointProperty property, @Nullable String before, List<Region> others) {
        final String value = datapoint.getProperties().get(property.getKey());
        if (value == null) {
            return isMissing(datapoint, property) ? Optional.of(message("missing", property.getName())) : Optional.empty();
        }
        if (value.equals(before)) {
            return Optional.empty();
        }
        if (property.getKind() == Kind.ID && isTaken(type, value, others)) {
            return Optional.of(message("taken", type.getName(), value));
        }
        if (!property.accepts(value)) {
            return Optional.of(message("value", property.getName()));
        }
        final boolean exists = property.getKind() == Kind.DATAPOINT
                ? isTaken(catalog.find(property.getTarget()).orElseThrow(), value, others) : values.exists(property, value);
        return exists ? Optional.empty() : Optional.of(message("unknown", property.getName(), value));
    }

    /** Whether the property that this one belongs to is filled in the way it asks. */
    private static boolean isMeant(Datapoint datapoint, DatapointProperty property) {
        final String needed = property.getNeeds() == null ? null : datapoint.getProperties().get(property.getNeeds());
        return property.getNeeds() == null || needed != null && (property.getNeedsValue() == null || property.getNeedsValue().equals(needed));
    }

    private boolean isTaken(DatapointType type, String id, List<Region> datapoints) {
        return datapoints.stream().filter(datapoint -> catalog.of(datapoint).filter(type::equals).isPresent())
                .anyMatch(datapoint -> id.equalsIgnoreCase(SavedDatapoints.propertiesOf(datapoint, type).get("id")));
    }

    static Component message(String key, String... words) {
        return Component.translatable("buildserver.datapoint." + key, Stream.of(words).map(Component::text).toList());
    }

    @Value
    static class Problem {

        /** The key of the property it is about. Null for the datapoint as a whole. */
        @Nullable String property;
        Component message;
    }
}
