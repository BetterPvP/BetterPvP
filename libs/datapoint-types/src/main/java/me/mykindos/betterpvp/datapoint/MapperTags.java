package me.mykindos.betterpvp.datapoint;

import dev.brauw.mapper.tag.PatternTag;
import dev.brauw.mapper.tag.RegionScope;
import dev.brauw.mapper.tag.TagRegistry;
import java.util.List;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/** Offers the properties of datapoints as tags in Mapper's own editor. */
@UtilityClass
public class MapperTags {

    public static void register(TagRegistry registry, List<DatapointType> types) {
        for (DatapointType type : types) {
            for (DatapointProperty property : type.getProperties()) {
                if (!property.getKey().equals(type.getRegionProperty())) {
                    registry.register(tag(property, scope(type)));
                }
            }
        }
    }

    private static RegionScope scope(DatapointType type) {
        if (type.getMark() != null) {
            return RegionScope.any();
        }
        return type.getRegionProperty() == null ? RegionScope.names(type.getRegion())
                : RegionScope.pattern(Pattern.quote(type.getRegion()) + ".+");
    }

    private static PatternTag tag(DatapointProperty property, RegionScope scope) {
        final String key = property.getKey();
        if (property.getKind() == DatapointProperty.Kind.FLAG) {
            return new PatternTag(key, key, key, property.getDescription(), true, scope);
        }
        final List<String> choices = property.getChoices();
        final String pattern = choices == null ? property.getKind().getPattern()
                : String.join("|", choices.stream().map(Pattern::quote).toList());
        final String hint = choices == null ? property.getKind().getHint() : String.join("|", choices);
        return new PatternTag(key, key + ":(?:" + pattern + ")", key + ":<" + hint + ">", property.getDescription(), true, scope);
    }
}
