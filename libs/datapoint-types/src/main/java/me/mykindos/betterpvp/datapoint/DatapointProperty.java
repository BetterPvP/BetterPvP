package me.mykindos.betterpvp.datapoint;

import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.Nullable;

/** Something a builder fills in on a datapoint. It is saved as the tag {@code key:value}, a {@link Kind#FLAG} as {@code key}. */
@Value
@With
public class DatapointProperty {

    String key;
    String name;
    String description;
    Kind kind;
    boolean required;
    /** The values it takes. Null when its kind says enough. */
    @Nullable List<String> choices;
    /** The id of the type it points at. For a {@link Kind#DATAPOINT} only. */
    @Nullable String target;
    /** The property that has to be filled in before this one means anything. */
    @Nullable String needs;
    /** What {@link #needs} has to be. Null when any value will do. */
    @Nullable String needsValue;
    /** The structure that the game places there for a value, with {@code *} for the value. Null when it places none. */
    @Nullable String structure;

    public static DatapointProperty of(String key, Kind kind, String name, String description) {
        return new DatapointProperty(key, name, description, kind, false, null, null, null, null, null);
    }

    public static DatapointProperty choice(String key, String name, String description, String... choices) {
        return of(key, Kind.CHOICE, name, description).withChoices(List.of(choices));
    }

    /** What other datapoints name this one by. No two of its type have the same. */
    public static DatapointProperty id(String description) {
        return of("id", Kind.ID, "Id", description);
    }

    /** The {@link #id} of a datapoint of another type. */
    public static DatapointProperty pointingAt(DatapointType type, String key, String name, String description) {
        return of(key, Kind.DATAPOINT, name, description).withTarget(type.getId());
    }

    public DatapointProperty require() {
        return withRequired(true);
    }

    public DatapointProperty onlyWith(String property) {
        return withNeeds(property);
    }

    public DatapointProperty onlyWhen(String property, String value) {
        return withNeeds(property).withNeedsValue(value);
    }

    @Getter
    @RequiredArgsConstructor
    public enum Kind {
        TEXT(".+", "text"),
        ID(".+", "text"),
        WHOLE_NUMBER("\\d+", "number"),
        NUMBER("\\d+\\.?\\d*|\\.\\d+", "number"),
        SIGNED_NUMBER("-?(?:\\d+\\.?\\d*|\\.\\d+)", "number"),
        CHOICE(".+", "choice"),
        FLAG("", ""),
        DATAPOINT(".+", "id"),
        COLOR("(?:[A-Za-z0-9_]+=)?(?:#?[0-9A-Fa-f]{6}|[a-z_]+)(?:,(?:[A-Za-z0-9_]+=)?(?:#?[0-9A-Fa-f]{6}|[a-z_]+))*", "colour"),
        MATERIAL(".+", "material"),
        PARTICLE(".+", "particle"),
        MAP_ICON(".+", "map icon"),
        /** A blueprint among the models of the asset store. */
        MODEL(".+", "blueprint"),
        /** An animation of the model in the property {@code model}. */
        ANIMATION(".+", "animation"),
        /** A structure in the asset store. */
        STRUCTURE(".+", "structure");

        /** Matches the values that are written the right way. Whether what they name exists is another matter. */
        private final String pattern;
        /** What a value is, for people. */
        private final String hint;
    }

    /** Whether what this one belongs to is filled in the way it asks. */
    public boolean isMeant(Map<String, String> filledIn) {
        final String needed = needs == null ? null : filledIn.get(needs);
        return needs == null || needed != null && (needsValue == null || needsValue.equals(needed));
    }

    /** Whether a value is written the right way. */
    public boolean accepts(String value) {
        return choices == null ? value.matches(kind.getPattern()) : choices.contains(value);
    }
}
