package me.mykindos.betterpvp.clans.scene;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** Text and people with their own code. */
@UtilityClass
public class SceneDatapoints {

    public static final DatapointType TEXT = DatapointType.builder().id("text").name("Text").group("Spawn").icon("oak_sign")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(ClansTextDisplayContent.PREFIX).regionProperty("text")
            .property(DatapointProperty.choice("text", "Text", "Which text floats here", "build_editor", "class_selector").require()).build();

    public static final DatapointType TRAVELER = DatapointType.builder().id("traveler").person(true).name("Travel Hub").group("Spawn").icon("compass")
            .shape(Shape.PERSPECTIVE).region("clans:traveler").build();

    public static final List<DatapointType> ALL = List.of(TEXT, TRAVELER);
}
