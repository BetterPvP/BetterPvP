package me.mykindos.betterpvp.clans.world.residents;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** The people who live somewhere, where they walk and what they show. */
@UtilityClass
public class ResidentDatapoints {

    public static final DatapointType ROUTE = DatapointType.builder().id("route").name("Route").group("General").icon("lead")
            .shape(Shape.PATH).region(Residents.ROUTE_POINT)
            .property(DatapointProperty.id("Names this route, so an NPC can walk it").require()).build();

    public static final DatapointType NPC = DatapointType.builder().id("npc").person(true).name("NPC").group("General").icon("villager_spawn_egg")
            .shape(Shape.PERSPECTIVE).region(Residents.RESIDENT_POINT)
            .property(DatapointProperty.of("name", Kind.TEXT, "Name", "Name shown on the nameplate").require())
            .property(DatapointProperty.of("skin", Kind.MODEL, "Skin", "Model its skin comes from. Without one it gets one of the townsfolk"))
            .property(DatapointProperty.of("interact", Kind.TEXT, "On click", "What right-clicking this NPC opens, such as trade"))
            .property(DatapointProperty.of("role", Kind.TEXT, "Role", "Role shown above the name"))
            .property(DatapointProperty.id("Names this NPC, so shown items can point at it"))
            .property(DatapointProperty.of("model", Kind.MODEL, "Model", "Base model"))
            .property(DatapointProperty.of("size", Kind.NUMBER, "Size", "How large the model is rendered"))
            .property(DatapointProperty.of("idle", Kind.TEXT, "Standing pose", "Animation played while standing"))
            .property(DatapointProperty.pointingAt(ROUTE, "route", "Route", "Route this NPC walks"))
            .property(DatapointProperty.of("walk", Kind.TEXT, "Walking pose", "Animation played while walking").onlyWith("route"))
            .property(DatapointProperty.of("speed", Kind.NUMBER, "Speed", "Walking speed multiplier").onlyWith("route"))
            .property(DatapointProperty.choice("mode", "Direction", "How the route cycles", "circular", "backtrack").onlyWith("route"))
            .property(DatapointProperty.of("dwell", Kind.WHOLE_NUMBER, "Wait time", "Milliseconds to pause at each waypoint").onlyWith("route"))
            .property(DatapointProperty.choice("nav", "Pathfinding",
                    "Walk the route exactly (direct), or find a way between its points (path)", "direct", "path").onlyWith("route"))
            .build();

    public static final DatapointType SHOWN_ITEM = DatapointType.builder().id("shown_item").name("Shown item").group("General").icon("item_frame")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(Residents.DISPLAY_POINT)
            .property(DatapointProperty.pointingAt(NPC, "resident", "NPC", "Whose item this is").require())
            .property(DatapointProperty.of("item", Kind.MATERIAL, "Item", "Material shown here").require())
            .property(DatapointProperty.of("scale", Kind.NUMBER, "Size", "Size of the shown item")).build();

    public static final List<DatapointType> ALL = List.of(NPC, ROUTE, SHOWN_ITEM);
}
