package me.mykindos.betterpvp.clans.clans.map;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

/** What the map shows. */
@UtilityClass
public class MapDatapoints {

    public static final DatapointType ICON = DatapointType.builder().id("map_icon").name("Map icon").group("Map").icon("globe_banner_pattern")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region("map_icon").mark(MapperIconProvider.ICON_TAG)
            .property(DatapointProperty.of(MapperIconProvider.ICON_TAG, Kind.MAP_ICON, "Icon", "The icon on the map").require())
            .property(DatapointProperty.of(MapperIconProvider.CAPTION_TAG, Kind.TEXT, "Caption", "The text under the icon")).build();
}
