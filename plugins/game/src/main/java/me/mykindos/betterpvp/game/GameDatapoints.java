package me.mykindos.betterpvp.game;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** Every type of datapoint that the minigames read. */
@UtilityClass
public class GameDatapoints {

    private static final DatapointProperty TEAM = DatapointProperty.choice("team", "Team", "Whose it is", "red", "blue").require();

    public static final List<DatapointType> TYPES = List.of(
            type("game_spawn", "Spawn point", "spawnpoint", Shape.PERSPECTIVE).icon("nether_star").viewpoint(true).build(),
            type("game_team_spawn", "Team spawn", "spawnpoint_", Shape.PERSPECTIVE).icon("diamond").viewpoint(true).regionProperty("team").property(TEAM).build(),
            type("game_team_selector", "Team selector", "team_selector_", Shape.PERSPECTIVE).icon("lantern").regionProperty("team").property(TEAM).build(),
            type("game_kit_selector", "Kit selector", "kit_selector_", Shape.PERSPECTIVE).icon("iron_chestplate").regionProperty("kit")
                    .property(DatapointProperty.choice("kit", "Kit", "Which kit it gives",
                            "assassin", "knight", "brute", "ranger", "mage", "warlock").require()).build(),
            type("game_flag", "Flag", "flag_", Shape.PERSPECTIVE).icon("flow_banner_pattern").regionProperty("team").property(TEAM).build(),
            type("game_capture_point", "Capture point", "capture_point_", Shape.BOX).icon("barrier").regionProperty("name")
                    .property(DatapointProperty.of("name", Kind.TEXT, "Name", "What players see it called").require()).build(),
            type("game_powerup", "Powerup", "", Shape.POINT).icon("glowstone_dust").shape(Shape.PERSPECTIVE).regionProperty("powerup")
                    .property(DatapointProperty.choice("powerup", "Powerup", "What it gives", "restock", "gem").require()).build(),
            type("game_bounds", "Map corner", "", Shape.POINT).icon("flint").shape(Shape.PERSPECTIVE).regionProperty("corner")
                    .property(DatapointProperty.choice("corner", "Corner", "Which corner of the map", "min_bounds", "max_bounds").require()).build());

    private static DatapointType.DatapointTypeBuilder type(String id, String name, String region, Shape shape) {
        return DatapointType.builder().id(id).name(name).group("Minigames").region(region).shape(shape);
    }
}
