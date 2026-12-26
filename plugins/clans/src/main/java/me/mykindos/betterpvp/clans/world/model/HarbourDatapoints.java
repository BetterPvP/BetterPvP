package me.mykindos.betterpvp.clans.world.model;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** The dock and the cannons on it. */
@UtilityClass
public class HarbourDatapoints {

    public static final DatapointType DOCK = DatapointType.builder().id("dock").name("Dock").group("Spawn").icon("oak_chest_boat")
            .shape(Shape.BOX).region("dock").build();

    public static final DatapointType CANNON = DatapointType.builder().id("human_cannon").name("Human cannon").group("Spawn").icon("fire_charge")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(HumanCannon.DATA_POINT).build();

    public static final DatapointType CANNON_LANDING = DatapointType.builder().id("cannon_landing").name("Cannon landing").group("Spawn").icon("arrow")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region("cannon_").regionProperty("place")
            .property(DatapointProperty.choice("place", "Place", "Which place the cannon fires people to", "dock", "plaza").require()).build();

    public static final List<DatapointType> ALL = List.of(DOCK, CANNON, CANNON_LANDING);
}
