package me.mykindos.betterpvp.clans.world.terrain;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** What the terrain scan looks at. */
@UtilityClass
public class TerrainDatapoints {

    public static final DatapointType AREA = DatapointType.builder().id("map_area").name("Map area").group("Map").icon("filled_map")
            .shape(Shape.POLYGON).shape(Shape.BOX).region("force_").regionProperty("terrain")
            .property(DatapointProperty.choice("terrain", "Terrain", "What the scan takes this for", "ocean", "beach", "mountain", "interior").require()).build();

    public static final DatapointType SCAN_BOUNDS = DatapointType.builder().id("scan_bounds").name("Scan bounds").group("Map").icon("map")
            .shape(Shape.BOX).region(TerrainCommand.SCAN_BOUNDS).build();

    /** Any point in the open sea. */
    public static final DatapointType OCEAN_SEED = DatapointType.builder().id("ocean_seed").name("Open sea").group("Map").icon("water_bucket")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(TerrainCommand.OCEAN_SEED).build();

    /** Any point on the summit. */
    public static final DatapointType MOUNTAIN_PEAK = DatapointType.builder().id("mountain_peak").name("Mountain peak").group("Map").icon("goat_horn")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(TerrainCommand.MOUNTAIN_PEAK).build();

    public static final List<DatapointType> ALL = List.of(AREA, SCAN_BOUNDS, OCEAN_SEED, MOUNTAIN_PEAK);
}
