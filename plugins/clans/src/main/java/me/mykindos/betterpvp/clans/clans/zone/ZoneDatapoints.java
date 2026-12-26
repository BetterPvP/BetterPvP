package me.mykindos.betterpvp.clans.clans.zone;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

/** Areas with rules of their own. The rules are in the files in {@code configs/zones}, under these names. */
@UtilityClass
public class ZoneDatapoints {

    public static final DatapointType ZONE = DatapointType.builder().id("zone").name("Zone").group("Spawn").icon("iron_sword")
            .shape(Shape.BOX).region("").regionProperty("zone")
            .property(DatapointProperty.choice("zone", "Zone", "Which rules apply here", "spawn", "fields").require()).build();
}
