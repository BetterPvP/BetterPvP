package me.mykindos.betterpvp.datapoint;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;
import org.jetbrains.annotations.Nullable;

/** A kind of datapoint that the game reads, defined beside the feature that reads it. */
@Value
@Builder
public class DatapointType {

    /** Never saved in a world, so it can change. */
    String id;
    /** What builders call it. */
    String name;
    /** Where it belongs, such as {@code Ships}. Builders see its types together, and can search on it. */
    String group;
    /** The item that builders know it by. */
    @Nullable String icon;
    /** How it can be drawn, the usual way first. */
    @Singular List<Shape> shapes;
    /** The name it is saved with, or what that name starts with when a property holds the rest. */
    String region;
    /** The property that is saved in the name, after {@link #region}, and not as a tag. */
    @Nullable String regionProperty;
    /** Set for a type that is known by this property, whatever its name is. */
    @Nullable String mark;
    /** Whether someone stands there in the game. Builders see a figure in their place. */
    boolean person;
    /** Set when it is about what a player sees from there, so a builder places it where they stand and look. */
    boolean viewpoint;
    /** Set when the structure it places keeps the direction it was saved in, whichever way the datapoint faces. */
    boolean unturned;
    @Singular List<DatapointProperty> properties;

    /** Whether a saved datapoint is of this type. */
    public boolean matches(Shape shape, String savedName, Set<String> tags) {
        return shapes.contains(shape) && isNamed(savedName, tags);
    }

    /** Whether a saved datapoint would be of this type in the right shape. Spaces around its name don't count, as the minigames ignore them. */
    public boolean isNamed(String savedName, Set<String> tags) {
        final String region = savedName.strip();
        if (mark != null) {
            return tags.stream().anyMatch(tag -> tag.equalsIgnoreCase(mark) || tag.regionMatches(true, 0, mark + ":", 0, mark.length() + 1));
        }
        if (regionProperty == null) {
            return region.equalsIgnoreCase(this.region);
        }
        return region.length() > this.region.length() && region.regionMatches(true, 0, this.region, 0, this.region.length())
                && property(regionProperty).accepts(region.substring(this.region.length()).toLowerCase(Locale.ROOT));
    }

    /** The structure that the game places at a datapoint with these properties. */
    public Optional<String> structureOf(Map<String, String> filledIn) {
        return properties.stream().filter(property -> property.getStructure() != null && !filledIn.getOrDefault(property.getKey(), "").isBlank())
                .map(property -> property.getStructure().replace("*", filledIn.get(property.getKey()))).findFirst();
    }

    public DatapointProperty property(String key) {
        return properties.stream().filter(property -> property.getKey().equals(key)).findAny().orElseThrow();
    }
}
