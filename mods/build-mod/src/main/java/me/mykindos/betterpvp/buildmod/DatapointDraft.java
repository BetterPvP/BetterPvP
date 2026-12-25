package me.mykindos.betterpvp.buildmod;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.Getter;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import org.jetbrains.annotations.Nullable;

/** A datapoint that someone is filling in. */
@Getter
final class DatapointDraft {

    /** Null for a new one. */
    private final @Nullable String id;
    /** The way the server has it. Null for a new one. */
    private final @Nullable Datapoint saved;
    private final Shape shape;
    private final Map<String, String> properties = new LinkedHashMap<>();
    private @Nullable DatapointType type;
    private String name = "";
    private List<Datapoint.Position> positions = List.of();
    private float yaw;
    private float pitch;

    DatapointDraft(Shape shape) {
        this.id = null;
        this.saved = null;
        this.shape = shape;
    }

    DatapointDraft(Datapoint saved, @Nullable DatapointType type) {
        this.id = saved.getId();
        this.saved = saved;
        this.shape = saved.getShape();
        this.properties.putAll(saved.getProperties());
        this.type = type;
        this.name = saved.getName();
        place(saved.getPositions(), saved.getYaw(), saved.getPitch());
    }

    /** A new one with the same type and properties. An id has to stay the only one, so it isn't copied. */
    DatapointDraft copy() {
        final DatapointDraft copy = new DatapointDraft(shape);
        copy.type = type;
        copy.name = name;
        copy.properties.putAll(properties);
        if (type != null) {
            type.getProperties().stream().filter(property -> property.getKind() == DatapointProperty.Kind.ID).map(DatapointProperty::getKey).forEach(copy.properties::remove);
        }
        return copy;
    }

    void place(List<Datapoint.Position> positions, float yaw, float pitch) {
        this.positions = positions;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    void rename(String name) {
        this.name = name;
    }

    boolean isModel() {
        return isModel(type);
    }

    /** Models have a slot of their own, so one stays a model and nothing else becomes one. */
    boolean canBecome(@Nullable DatapointType type) {
        return isModel(type) == isModel();
    }

    private static boolean isModel(@Nullable DatapointType type) {
        return type != null && type.getId().equals(Datapoint.MODEL);
    }

    /** What only the old type has goes. A builder's own properties stay. */
    void become(@Nullable DatapointType type) {
        if (this.type != null) {
            this.type.getProperties().stream().map(DatapointProperty::getKey).filter(key -> type == null || find(type, key).isEmpty()).forEach(properties::remove);
        }
        if (type == null && this.type != null) {
            name = "";
        }
        this.type = type;
    }

    /** The properties it can't be saved without. */
    List<DatapointProperty> required() {
        return type == null ? List.of() : type.getProperties().stream().filter(property -> property.isRequired() && property.isMeant(properties)).toList();
    }

    /** What is filled in beside the required ones. */
    List<String> extras() {
        final List<String> required = required().stream().map(DatapointProperty::getKey).toList();
        return properties.keySet().stream().filter(key -> !required.contains(key)).toList();
    }

    /** What its type has that isn't filled in and doesn't have to be. */
    List<DatapointProperty> offered() {
        return type == null ? List.of() : type.getProperties().stream()
                .filter(property -> !property.isRequired() && property.isMeant(properties) && !properties.containsKey(property.getKey())).toList();
    }

    /** Empty for one that a builder made up. */
    Optional<DatapointProperty> find(String key) {
        return type == null ? Optional.empty() : find(type, key);
    }

    private static Optional<DatapointProperty> find(DatapointType type, String key) {
        return type.getProperties().stream().filter(property -> property.getKey().equals(key)).findAny();
    }

    /** How many things are left to fill in. */
    int left() {
        return type == null ? name.isBlank() ? 1 : 0 : (int) required().stream()
                .filter(property -> properties.getOrDefault(property.getKey(), "").isBlank()
                        && !(property.getKind() == DatapointProperty.Kind.FLAG && properties.containsKey(property.getKey()))).count();
    }

    Datapoint toMessage() {
        return new Datapoint(id, type == null ? null : type.getId(), name.strip(), shape, positions, yaw, pitch, new LinkedHashMap<>(properties));
    }
}
