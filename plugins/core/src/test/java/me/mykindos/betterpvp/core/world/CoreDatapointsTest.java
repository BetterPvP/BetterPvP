package me.mykindos.betterpvp.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import me.mykindos.betterpvp.core.CoreDatapoints;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.world.construction.FitCheck;
import me.mykindos.betterpvp.core.world.site.ArrivalPoints;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The names Core looks for are those of a datapoint type")
class CoreDatapointsTest {

    @Test
    void names() {
        assertEquals(List.of("arrival"), typesOf(ArrivalPoints.DEFAULT_MARKER, Shape.PERSPECTIVE));
        assertEquals(List.of("camera"), typesOf(CameraMarkers.CAMERA_POINT, Shape.PERSPECTIVE));
        assertEquals(List.of("build_zone"), typesOf(FitCheck.BUILD_ZONE, Shape.BOX));
        assertEquals(List.of("build_layer"), typesOf("roof", Shape.BOX, "layer:3"));
        assertEquals(List.of(), typesOf("roof", Shape.BOX));
    }

    private static List<String> typesOf(String name, Shape shape, String... tags) {
        return CoreDatapoints.TYPES.stream().filter(type -> type.matches(shape, name, Set.of(tags))).map(DatapointType::getId).toList();
    }
}
