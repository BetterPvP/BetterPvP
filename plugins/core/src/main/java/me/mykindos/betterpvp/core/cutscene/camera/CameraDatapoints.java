package me.mykindos.betterpvp.core.cutscene.camera;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

/** What a camera angle is drawn as. */
@UtilityClass
public class CameraDatapoints {

    public static final DatapointType CAMERA = DatapointType.builder().id("camera").name("Camera").group("General").icon("spyglass").viewpoint(true)
            .shape(Shape.PERSPECTIVE).region(CameraMarkers.CAMERA_POINT)
            .property(DatapointProperty.id("Names this camera angle, so a cutscene shot can point at it").require()).build();
}
