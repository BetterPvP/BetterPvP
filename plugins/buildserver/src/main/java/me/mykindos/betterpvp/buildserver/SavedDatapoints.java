package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.region.CuboidRegion;
import dev.brauw.mapper.region.PathRegion;
import dev.brauw.mapper.region.PerspectiveRegion;
import dev.brauw.mapper.region.PointRegion;
import dev.brauw.mapper.region.PolygonRegion;
import dev.brauw.mapper.region.Region;
import dev.brauw.mapper.region.RegionOptions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.Nullable;

/** Turns what Mapper saves into what the mod shows, and back. The game reads tags as {@code key:value} or as {@code key}. */
@UtilityClass
class SavedDatapoints {

    static Shape shapeOf(Region region) {
        return switch (region.getType()) {
            case POINT -> Shape.POINT;
            case PERSPECTIVE -> Shape.PERSPECTIVE;
            case CUBOID -> Shape.BOX;
            case POLYGON -> Shape.POLYGON;
            case PATH -> Shape.PATH;
        };
    }

    static Set<String> tagsOf(Region region) {
        // Mapper leaves it out for a datapoint without tags
        return Objects.requireNonNullElse(region.getOptions().getTags(), Set.of());
    }

    static Datapoint read(Region region, @Nullable DatapointType type) {
        final PerspectiveRegion facing = region instanceof PerspectiveRegion perspective ? perspective : null;
        return new Datapoint(region.getId().toString(), type == null ? null : type.getId(), region.getName(), shapeOf(region),
                positionsOf(region).map(at -> new Datapoint.Position(at.getX(), at.getY(), at.getZ())).toList(),
                facing == null ? 0 : facing.getYaw(), facing == null ? 0 : facing.getPitch(), propertiesOf(region, type));
    }

    private static Stream<Location> positionsOf(Region region) {
        return switch (region) {
            case PointRegion point -> Stream.of(point.getLocation());
            case CuboidRegion box -> Stream.of(box.getMin(), box.getMax());
            case PolygonRegion polygon -> polygon.getChildren().stream().flatMap(SavedDatapoints::positionsOf);
            case PathRegion path -> path.getPoints().stream();
            default -> throw new IllegalArgumentException("Unknown region " + region.getType());
        };
    }

    static Map<String, String> propertiesOf(Region region, @Nullable DatapointType type) {
        final Map<String, String> properties = new LinkedHashMap<>();
        if (type != null && type.getRegionProperty() != null) {
            final String value = region.getName().strip().substring(type.getRegion().length());
            final DatapointProperty property = type.property(type.getRegionProperty());
            properties.put(property.getKey(), property.getChoices() == null ? value : value.toLowerCase(Locale.ROOT));
        }
        for (String saved : tagsOf(region)) {
            final String tag = saved.strip();
            final int separator = tag.indexOf(':');
            final boolean hasValue = separator > 0 && separator < tag.length() - 1;
            properties.put(spell(hasValue ? tag.substring(0, separator) : tag, type), hasValue ? tag.substring(separator + 1).strip() : "");
        }
        return properties;
    }

    /** The game looks at neither the spaces around a key nor its case. */
    private static String spell(String key, @Nullable DatapointType type) {
        final String plain = key.strip();
        return type == null ? plain : type.getProperties().stream().map(DatapointProperty::getKey)
                .filter(plain::equalsIgnoreCase).findAny().orElse(plain);
    }

    /** A datapoint with its properties the way the game reads them, so that checks see the same. */
    static Datapoint tidy(Datapoint datapoint, @Nullable DatapointType type) {
        final Map<String, String> properties = new LinkedHashMap<>();
        datapoint.getProperties().forEach((key, value) -> properties.put(spell(key, type), value.strip()));
        if (type != null) {
            type.getProperties().stream().filter(property -> property.getKind() != DatapointProperty.Kind.FLAG)
                    .forEach(property -> properties.remove(property.getKey(), ""));
        }
        return new Datapoint(datapoint.getId(), datapoint.getType(), datapoint.getName(), datapoint.getShape(),
                datapoint.getPositions(), datapoint.getYaw(), datapoint.getPitch(), properties);
    }

    /**
     * @param old the datapoint it replaces, which it takes the id, the colour and the spelling of the name from
     * @param oldType what that one was
     */
    static Region write(Datapoint datapoint, @Nullable DatapointType type, @Nullable Region old, @Nullable DatapointType oldType, World world) {
        final UUID id = old == null ? UUID.randomUUID() : old.getId();
        final String name = nameOf(datapoint, type, old, oldType);
        final Set<String> tags = new LinkedHashSet<>();
        datapoint.getProperties().forEach((key, value) -> {
            if (type == null || !key.equals(type.getRegionProperty())) {
                tags.add(value.isEmpty() ? key : key + ":" + value);
            }
        });
        final RegionOptions.RegionOptionsBuilder options = RegionOptions.builder().tags(tags);
        if (old != null) {
            options.color(old.getOptions().getColor());
        }
        final List<Location> positions = datapoint.getPositions().stream()
                .map(at -> new Location(world, at.getX(), at.getY(), at.getZ(), datapoint.getYaw(), datapoint.getPitch())).toList();
        if (old != null && shapeOf(old) == datapoint.getShape() && (datapoint.getShape() == Shape.POINT || datapoint.getShape() == Shape.PATH)) {
            keepDirections(positions, positionsOf(old).toList());
        }
        return switch (datapoint.getShape()) {
            case POINT -> new PointRegion(id, name, positions.getFirst(), options.build());
            case PERSPECTIVE -> new PerspectiveRegion(id, name, positions.getFirst(), options.build(), datapoint.getYaw(), datapoint.getPitch());
            case BOX -> {
                // Mapper only sorts the corners of a new one
                final BoundingBox box = BoundingBox.of(positions.get(0), positions.get(1));
                yield new CuboidRegion(id, name, box.getMin().toLocation(world), box.getMax().toLocation(world), options.build());
            }
            case PATH -> new PathRegion(id, name, positions, options.build());
            case POLYGON -> {
                final List<CuboidRegion> boxes = new ArrayList<>();
                for (int i = 0; i < positions.size(); i += 2) {
                    boxes.add(new CuboidRegion(name, positions.get(i), positions.get(i + 1)));
                }
                yield new PolygonRegion(id, name, boxes, options.build());
            }
        };
    }

    /**
     * The mod only knows the direction of a perspective. The points of a path have one too, which residents turn to at each stop.
     * With as many points as before, one of them was moved at most. Otherwise the points that stayed are found by their place.
     */
    private static void keepDirections(List<Location> positions, List<Location> before) {
        int next = 0;
        for (int i = 0; i < positions.size(); i++) {
            final Location at = positions.get(i);
            int same = i;
            if (positions.size() != before.size()) {
                same = next;
                while (same < before.size() && !before.get(same).toVector().equals(at.toVector())) {
                    same++;
                }
            }
            if (same < before.size()) {
                at.setYaw(before.get(same).getYaw());
                at.setPitch(before.get(same).getPitch());
                next = same + 1;
            }
        }
    }

    private static String nameOf(Datapoint datapoint, @Nullable DatapointType type, @Nullable Region old, @Nullable DatapointType oldType) {
        if (type == null) {
            return datapoint.getName();
        }
        if (type.getMark() != null) {
            return old == null || oldType != null && !oldType.equals(type) ? type.getRegion() : old.getName();
        }
        final String name = type.getRegionProperty() == null ? type.getRegion()
                : type.getRegion() + datapoint.getProperties().getOrDefault(type.getRegionProperty(), "");
        return old != null && old.getName().strip().equalsIgnoreCase(name) ? old.getName() : name;
    }
}
