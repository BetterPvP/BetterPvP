package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import org.bukkit.Keyed;
import org.bukkit.Registry;

/** The names that a property can have when they are Minecraft's, such as those of its materials. */
@Singleton
class PropertyValues {

    private static final int SHOWN = 100;

    private final DatapointCatalog catalog;
    private final Map<Kind, List<String>> names = Map.of(
            Kind.MATERIAL, in(Registry.ITEM.stream()),
            // Some need more than a name, such as the colour of dust, and can't be shown without it
            Kind.PARTICLE, in(Registry.PARTICLE_TYPE.stream().filter(particle -> particle.getDataType() == Void.class)),
            Kind.MAP_ICON, in(Registry.MAP_DECORATION_TYPE.stream()));

    @Inject
    PropertyValues(DatapointCatalog catalog) {
        this.catalog = catalog;
    }

    private static List<String> in(Stream<? extends Keyed> values) {
        return values.map(value -> value.getKey().getKey()).sorted().toList();
    }

    /** Whether something with this name exists, as far as this knows about its kind. */
    boolean exists(DatapointProperty property, String value) {
        final List<String> known = names.get(property.getKind());
        return known == null || known.contains(value.toLowerCase(Locale.ROOT));
    }

    Choices find(FindChoices request) {
        final String search = request.getSearch().toLowerCase(Locale.ROOT);
        final List<String> found = catalog.find(request.getDatapointType()).stream().flatMap(type -> type.getProperties().stream())
                .filter(property -> property.getKey().equals(request.getProperty()))
                .flatMap(property -> names.getOrDefault(property.getKind(), List.of()).stream())
                .filter(name -> name.contains(search)).toList();
        return new Choices(request.getDatapointType(), request.getProperty(), request.getSearch(), found.size(), found.stream().limit(SHOWN).toList());
    }
}
