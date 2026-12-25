package me.mykindos.betterpvp.core;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.core.cutscene.camera.CameraDatapoints;
import me.mykindos.betterpvp.core.world.construction.ConstructionDatapoints;
import me.mykindos.betterpvp.core.world.site.ArrivalDatapoints;
import me.mykindos.betterpvp.datapoint.DatapointType;

import java.util.List;

/** Every type of datapoint that Core reads. */
@UtilityClass
public class CoreDatapoints {

    public static final List<DatapointType> TYPES = List.of(ArrivalDatapoints.ARRIVAL, CameraDatapoints.CAMERA,
            ConstructionDatapoints.BUILD_ZONE, ConstructionDatapoints.LAYER);
}
