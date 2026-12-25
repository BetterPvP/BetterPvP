package me.mykindos.betterpvp.clans.world.veloran.gateway;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** The parts of the Sundered Gate. */
@UtilityClass
public class GatewayDatapoints {

    public static final DatapointType GATEWAY = DatapointType.builder().id("gateway").name("Gateway").group("Clans / Gateways")
            .shape(Shape.BOX).region(SunderedGate.REGION_NAME).build();

    public static final DatapointType PORTAL = DatapointType.builder().id("gateway_portal").name("Gateway portal").group("Clans / Gateways")
            .shape(Shape.BOX).region(SunderedGate.PORTAL_NAME).build();

    public static final DatapointType MARKER = DatapointType.builder().id("gateway_marker").name("Gateway portal centre").group("Clans / Gateways")
            .shape(Shape.PERSPECTIVE).region(SunderedGate.PORTAL_MARKER_NAME).build();

    public static final List<DatapointType> ALL = List.of(GATEWAY, PORTAL, MARKER);
}
