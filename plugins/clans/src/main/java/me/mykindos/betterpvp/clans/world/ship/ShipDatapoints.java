package me.mykindos.betterpvp.clans.world.ship;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import me.mykindos.betterpvp.structure.StructureAnchor;

import java.util.List;

/** Where ships moor, and what a ship is built around. */
@UtilityClass
public class ShipDatapoints {

    public static final DatapointType BERTH = DatapointType.builder().id("ship_berth").name("Ship berth").group("Ships").icon("oak_boat")
            .shape(Shape.PERSPECTIVE).region(ShipService.BERTH_POINT)
            .property(DatapointProperty.id("Names this mooring so a navigator can point at it").require())
            .property(DatapointProperty.of("structure", Kind.STRUCTURE, "Ship", "Which ship is moored here. Without one it is filled while the game runs").withStructure("*")).build();

    public static final DatapointType NAVIGATOR = DatapointType.builder().id("navigator").person(true).name("Navigator").group("Ships").icon("paper")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(ShipService.NAVIGATOR_POINT)
            .property(DatapointProperty.pointingAt(BERTH, "ship", "Ship berth", "The mooring this navigator boards you onto").require()).build();

    public static final DatapointType ANCHOR = DatapointType.builder().id("structure_anchor").name("Structure anchor").group("Structures").icon("structure_block")
            .shape(Shape.PERSPECTIVE).region(StructureAnchor.POINT)
            .property(DatapointProperty.of("capacity", Kind.WHOLE_NUMBER, "Capacity", "How many can sail on this ship, captain included")).build();

    public static final DatapointType BOARDING = DatapointType.builder().id("ship_board").name("Boarding point").group("Ships").icon("ender_pearl").viewpoint(true)
            .shape(Shape.PERSPECTIVE).region(ShipService.BOARD_POINT).build();

    public static final DatapointType HELM = DatapointType.builder().id("ship_helm").name("Ship helm").group("Ships").icon("nautilus_shell")
            .shape(Shape.PERSPECTIVE).region(ShipHelms.HELM_POINT).build();

    public static final List<DatapointType> ALL = List.of(BERTH, NAVIGATOR, ANCHOR, BOARDING, HELM);
}
