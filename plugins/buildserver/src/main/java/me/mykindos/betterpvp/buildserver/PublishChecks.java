package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoints.Region;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Says what is wrong with the datapoints of a build or a structure before it is published. */
@Singleton
class PublishChecks {

    private static final String ANCHOR = "structure_anchor";
    /** What a ship needs, and what only a ship has. */
    private static final List<String> SHIP = List.of("ship_board", "ship_helm");

    private final DatapointCatalog catalog;
    private final DatapointChecks checks;

    @Inject
    PublishChecks(DatapointCatalog catalog, DatapointChecks checks) {
        this.catalog = catalog;
        this.checks = checks;
    }

    /** The first datapoint that keeps a build from being published. */
    Optional<Component> find(String build, List<Region> datapoints) {
        return datapoints.stream().flatMap(datapoint -> checks.findSaved(datapoint, datapoints).map(problem -> refusal(build, datapoint, problem)).stream()).findFirst();
    }

    /** The same for a structure. The game takes any one of two anchors, boarding points or helms, so it can't have a second. */
    Optional<Component> findInStructure(String structure, List<Region> datapoints) {
        return find(structure, datapoints).or(() -> Stream.concat(Stream.of(ANCHOR), SHIP.stream()).map(type -> ofType(type, datapoints)).filter(found -> found.size() > 1)
                .map(found -> refusal(structure, found.get(1), DatapointChecks.message("second", typeOf(found.get(1)).getName()))).findFirst());
    }

    /** What a structure lacks when it is a ship. The game can do without. */
    List<Component> findLacking(String structure, List<Region> datapoints) {
        final boolean ship = SHIP.stream().anyMatch(type -> !ofType(type, datapoints).isEmpty())
                || ofType(ANCHOR, datapoints).stream().anyMatch(anchor -> SavedDatapoints.propertiesOf(anchor, typeOf(anchor)).containsKey("capacity"));
        return SHIP.stream().filter(type -> ship && ofType(type, datapoints).isEmpty()).<Component>map(type -> Component.translatable("buildserver.publish.ship-lacks",
                NamedTextColor.YELLOW, Component.text(structure), Component.text(catalog.find(type).orElseThrow().getName()))).toList();
    }

    private List<Region> ofType(String id, List<Region> datapoints) {
        return datapoints.stream().filter(datapoint -> catalog.of(datapoint).filter(type -> type.getId().equals(id)).isPresent()).toList();
    }

    private DatapointType typeOf(Region datapoint) {
        return catalog.of(datapoint).or(() -> catalog.named(datapoint)).orElseThrow();
    }

    private Component refusal(String build, Region datapoint, Component problem) {
        final Datapoint.Position at = SavedDatapoints.read(datapoint, null).getPositions().getFirst();
        final String block = "%d %d %d".formatted((int) Math.floor(at.getX()), (int) Math.floor(at.getY()), (int) Math.floor(at.getZ()));
        return Component.translatable("buildserver.publish.datapoint", NamedTextColor.RED, Component.text(build),
                Component.text(typeOf(datapoint).getName()), Component.text(block), problem);
    }
}
