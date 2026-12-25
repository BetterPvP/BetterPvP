package me.mykindos.betterpvp.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The names the minigames look for are those of a datapoint type")
class GameDatapointsTest {

    @Test
    void teams() {
        for (TeamProperties team : List.of(TeamProperties.defaultBlue(1), TeamProperties.defaultRed(1))) {
            final String name = team.name().toLowerCase(Locale.ROOT);
            assertEquals(Set.of("game_team_spawn"), typesOf("spawnpoint_" + name, Shape.PERSPECTIVE));
            assertEquals(Set.of("game_team_selector"), typesOf("team_selector_" + name, Shape.PERSPECTIVE));
            assertEquals(Set.of("game_flag"), typesOf("flag_" + name, Shape.PERSPECTIVE));
        }
    }

    @Test
    void kits() {
        for (Role role : Role.values()) {
            assertEquals(Set.of("game_kit_selector"), typesOf("kit_selector_" + role.getName().toLowerCase(Locale.ROOT), Shape.PERSPECTIVE));
        }
    }

    @Test
    void places() {
        assertEquals(Set.of("game_spawn"), typesOf("spawnpoint", Shape.PERSPECTIVE));
        assertEquals(Set.of("game_capture_point"), typesOf("capture_point_market", Shape.BOX));
        assertTrue(Stream.of("restock", "gem").allMatch(name -> typesOf(name, Shape.POINT).equals(Set.of("game_powerup"))));
        assertTrue(Stream.of("min_bounds", "max_bounds").allMatch(name -> typesOf(name, Shape.POINT).equals(Set.of("game_bounds"))));
    }

    private static Set<String> typesOf(String name, Shape shape) {
        return GameDatapoints.TYPES.stream().filter(type -> type.matches(shape, name, Set.of())).map(DatapointType::getId).collect(Collectors.toSet());
    }
}
