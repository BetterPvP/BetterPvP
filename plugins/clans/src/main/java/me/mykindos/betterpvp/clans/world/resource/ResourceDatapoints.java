package me.mykindos.betterpvp.clans.world.resource;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** Where resources are. Their names are what the files in {@code configs/scenes/props} match. */
@UtilityClass
public class ResourceDatapoints {

    private static final DatapointProperty LEVEL = DatapointProperty.of("level", Kind.WHOLE_NUMBER, "Level", "Overrides the required profession level for this placement");
    private static final DatapointProperty NAME = DatapointProperty.of("name", Kind.TEXT, "Name", "Overrides the display name for this placement");

    public static final DatapointType TREE = DatapointType.builder().id("resource").name("Resource").group("Resources").icon("iron_axe")
            .shape(Shape.PERSPECTIVE).region("").regionProperty("resource")
            .property(DatapointProperty.choice("resource", "Resource", "What grows here", "willow").require()).property(LEVEL).property(NAME).build();

    public static final DatapointType AREA = DatapointType.builder().id("resource_area").name("Resource area").group("Resources").icon("raw_copper")
            .shape(Shape.BOX).region("").regionProperty("resource")
            .property(DatapointProperty.choice("resource", "Resource", "What can be gathered here", "copper_mine", "training_mine", "trout_pond").require())
            .property(LEVEL).property(NAME).build();

    /** Floats the name and level of the resource area around it. */
    public static final DatapointType LABEL = DatapointType.builder().id("resource_label").name("Resource label").group("Resources").icon("name_tag")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region("label").build();

    public static final List<DatapointType> ALL = List.of(TREE, AREA, LABEL);
}
