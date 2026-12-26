package me.mykindos.betterpvp.core.world.construction;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

/** The ground that structures can be built on, and the order their blocks go down in. */
@UtilityClass
public class ConstructionDatapoints {

    public static final DatapointType BUILD_ZONE = DatapointType.builder().id("build_zone").name("Build zone").group("Camps").icon("brick")
            .shape(Shape.BOX).region(FitCheck.BUILD_ZONE)
            .property(DatapointProperty.of("near_water", Kind.FLAG, "Near water", "Takes structures that need water beside them")).build();

    public static final DatapointType LAYER = DatapointType.builder().id("build_layer").name("Build layer").group("Structures").icon("painting")
            .shape(Shape.BOX).region("layer").mark("layer")
            .property(DatapointProperty.of("layer", Kind.WHOLE_NUMBER, "Layer",
                    "The height at which everything in this box is built. Blocks go down from the lowest height up").require()).build();
}
