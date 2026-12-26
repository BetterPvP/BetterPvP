package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.brauw.mapper.tag.TagRegistry;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.DatapointTypes;
import me.mykindos.betterpvp.datapoint.MapperTags;
import me.mykindos.betterpvp.datapoint.Shape;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The types of datapoints in the build server's jar")
class DatapointTypesFileTest {

    private final List<DatapointType> types = DatapointTypes.read(new InputStreamReader(
            DatapointTypesFileTest.class.getResourceAsStream("/datapoint-types.json"), StandardCharsets.UTF_8));

    @Test
    @DisplayName("come from every plugin, and what they point at is a type with an id")
    void complete() {
        assertTrue(types.stream().map(DatapointType::getId).toList()
                .containsAll(List.of("camera", "npc", "shopkeeper", "game_flag")));
        for (DatapointType type : types) {
            for (DatapointProperty property : type.getProperties()) {
                if (property.getKind() == DatapointProperty.Kind.DATAPOINT) {
                    final DatapointType target = types.stream().filter(other -> other.getId().equals(property.getTarget()))
                            .findAny().orElseThrow();
                    assertEquals(DatapointProperty.Kind.ID, target.property("id").getKind());
                }
                if (property.getNeeds() != null) {
                    type.property(property.getNeeds());
                }
            }
        }
    }

    @Test
    @DisplayName("tell the datapoints of today's worlds apart by name and shape")
    void tellsThemApart() {
        assertEquals(Set.of("npc"), matching(Shape.PERSPECTIVE, "npc_resident", Set.of("id:guard")));
        assertEquals(Set.of("resource_area"), matching(Shape.BOX, "training_mine", Set.of("level:3")));
        assertEquals(Set.of("zone"), matching(Shape.BOX, "fields", Set.of()));
        assertEquals(Set.of("gateway"), matching(Shape.BOX, "clans:gateway_sundered", Set.of()));
        assertEquals(Set.of("upgrade_spot"), matching(Shape.POINT, "upgrade:great_bell", Set.of()));
        assertEquals(Set.of("map_area"), matching(Shape.BOX, "Force_Ocean", Set.of()));
        assertEquals(Set.of("game_spawn"), matching(Shape.PERSPECTIVE, "spawnpoint", Set.of()));
        assertEquals(Set.of("game_team_spawn"), matching(Shape.PERSPECTIVE, "spawnpoint_red", Set.of()));
        assertEquals(Set.of("game_team_spawn"), matching(Shape.PERSPECTIVE, "spawnpoint_red ", Set.of()));
        assertEquals(Set.of("game_kit_selector"), matching(Shape.PERSPECTIVE, "kit_selector_mage", Set.of()));
        assertEquals(Set.of("game_capture_point"), matching(Shape.BOX, "capture_point_market", Set.of()));
        assertEquals(Set.of("game_powerup"), matching(Shape.POINT, "restock", Set.of()));
        assertEquals(Set.of("game_bounds"), matching(Shape.POINT, "min_bounds", Set.of()));
        assertEquals(Set.of("arrival"), matching(Shape.PERSPECTIVE, "ship_arrive", Set.of("name:North Harbour")));
        assertEquals(Set.of("cannon_landing"), matching(Shape.PERSPECTIVE, "cannon_dock", Set.of()));
        assertEquals(Set.of("human_cannon"), matching(Shape.PERSPECTIVE, "human_cannon", Set.of()));
        assertEquals(Set.of("dock"), matching(Shape.BOX, "dock", Set.of()));
        assertEquals(Set.of("resource_label"), matching(Shape.POINT, "label", Set.of()));
        assertEquals(Set.of("route"), matching(Shape.PATH, "npc_route", Set.of("id:cobb")));
        assertEquals(Set.of("camp_start"), matching(Shape.PERSPECTIVE, "camp_start", Set.of("structure:dock")));
        assertEquals(Set.of("text"), matching(Shape.POINT, "clans:text_build_editor", Set.of()));
        assertEquals(Set.of("shopkeeper"), matching(Shape.PERSPECTIVE, "shops:attuner", Set.of()));
        assertEquals(Set.of("map_icon"), matching(Shape.POINT, "market", Set.of("icon:banner_red")));
        assertEquals(Set.of(), matching(Shape.POINT, "npc_resident", Set.of()));
        assertEquals(Set.of(), matching(Shape.POINT, "something_else", Set.of()));
    }

    @Test
    @DisplayName("have an icon each, and only what a player sees from is placed from the builder's view")
    void icons() {
        assertEquals(List.of(), types.stream().filter(type -> type.getIcon() == null || Material.matchMaterial(type.getIcon()) == null).map(DatapointType::getId).toList());
        assertEquals(Set.of("camera", "arrival", "respawn", "ship_board", "game_spawn", "game_team_spawn"),
                types.stream().filter(DatapointType::isViewpoint).map(DatapointType::getId).collect(Collectors.toSet()));
    }

    @Test
    @DisplayName("have every look of a prop that a placed model has too")
    void prop() {
        final DatapointType prop = types.stream().filter(type -> type.getId().equals(Datapoint.PROP)).findAny().orElseThrow();
        final Map<String, String> looks = Stream.of("model", "skin", "size", "color", "idle").collect(Collectors.toMap(key -> prop.property(key).getKey(), key -> "x"));
        assertTrue(new Datapoint(null, prop.getId(), "", Shape.PERSPECTIVE, List.of(), 0, 0, looks).canBecomeModel());
    }

    @Test
    @DisplayName("are offered in Mapper's own editor")
    void inMapper() {
        final TagRegistry registry = new TagRegistry();
        MapperTags.register(registry, types);
        assertTrue(registry.match("prop", "sound_interval:40").isPresent());
        assertTrue(registry.match("prop", "dwell:40").isEmpty());
        assertTrue(registry.match("prop", "spin:-90").isPresent());
        assertTrue(registry.match("prop", "size:-1").isEmpty());
        assertTrue(registry.match("build_zone", "near_water").isPresent());
        assertTrue(registry.match("copper_mine", "level:3").isPresent());
        assertTrue(registry.match("ship_berth", "level:3").isEmpty());
    }

    private Set<String> matching(Shape shape, String name, Set<String> tags) {
        return types.stream().filter(type -> type.matches(shape, name, tags)).map(DatapointType::getId).collect(Collectors.toSet());
    }
}
