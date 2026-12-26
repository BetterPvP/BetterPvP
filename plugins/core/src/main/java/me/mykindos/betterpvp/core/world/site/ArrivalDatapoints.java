package me.mykindos.betterpvp.core.world.site;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

/** Where people land when they reach a world. */
@UtilityClass
public class ArrivalDatapoints {

    public static final DatapointType ARRIVAL = DatapointType.builder().id("arrival").name("Arrival point").group("General").icon("ender_eye").viewpoint(true)
            .shape(Shape.PERSPECTIVE).region(ArrivalPoints.DEFAULT_MARKER)
            .property(DatapointProperty.of("name", Kind.TEXT, "Name", "What this landing is called, for a destination that picks a fixed one")).build();
}
