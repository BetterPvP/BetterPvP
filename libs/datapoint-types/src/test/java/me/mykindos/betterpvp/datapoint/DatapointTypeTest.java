package me.mykindos.betterpvp.datapoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.brauw.mapper.tag.TagRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("A type of datapoint")
class DatapointTypeTest {

    public static final List<DatapointType> TYPES = List.of(
            DatapointType.builder().id("berth").name("Ship berth").group("Ships").shape(Shape.PERSPECTIVE).region("ship_berth")
                    .property(DatapointProperty.id("Names this berth").require()).build(),
            DatapointType.builder().id("keeper").name("Shopkeeper").group("Shops").shape(Shape.PERSPECTIVE).region("shops:").regionProperty("type")
                    .property(DatapointProperty.choice("type", "Shop", "Who stands there", "fisherman", "farmer").require())
                    .property(DatapointProperty.of("size", Kind.NUMBER, "Size", "How large it is")).build(),
            DatapointType.builder().id("icon").name("Map icon").group("Map").shape(Shape.POINT).region("map_icon").mark("icon")
                    .property(DatapointProperty.of("icon", Kind.MAP_ICON, "Icon", "What the map shows").require())
                    .property(DatapointProperty.of("hidden", Kind.FLAG, "Hidden", "Keeps it off the map")
                            .onlyWhen("icon", "red_marker")).build());

    private static boolean matches(int type, Shape shape, String region, String... tags) {
        return TYPES.get(type).matches(shape, region, Set.of(tags));
    }

    @Test
    @DisplayName("is known by its name, by what its name starts with, or by a tag, and always by its shape")
    void matches() {
        assertTrue(matches(0, Shape.PERSPECTIVE, "Ship_Berth"));
        assertTrue(matches(0, Shape.PERSPECTIVE, "ship_berth "));
        assertFalse(matches(0, Shape.POINT, "ship_berth"));
        assertFalse(matches(0, Shape.PERSPECTIVE, "ship_berth_2"));

        assertTrue(matches(1, Shape.PERSPECTIVE, "shops:farmer"));
        assertTrue(matches(1, Shape.PERSPECTIVE, "shops:farmer "));
        assertFalse(matches(1, Shape.PERSPECTIVE, "shops:"));
        assertFalse(matches(1, Shape.PERSPECTIVE, "shops:pirate"));

        assertTrue(matches(2, Shape.POINT, "dock", "icon:red_marker"));
        assertTrue(matches(2, Shape.POINT, "dock", "ICON"));
        assertFalse(matches(2, Shape.POINT, "dock", "icons:red_marker"));
    }

    @Test
    @DisplayName("asks for a property only when what it belongs to is filled in that way")
    void isMeant() {
        final DatapointProperty hidden = TYPES.get(2).property("hidden");
        assertTrue(hidden.isMeant(Map.of("icon", "red_marker")));
        assertFalse(hidden.isMeant(Map.of("icon", "player")));
        assertFalse(hidden.isMeant(Map.of()));
        assertTrue(TYPES.get(2).property("icon").isMeant(Map.of()));
    }

    @Test
    @DisplayName("takes values that are written the way their kind asks")
    void accepts() {
        final DatapointProperty number = TYPES.get(1).property("size");
        assertTrue(number.accepts("1.5"));
        assertTrue(number.accepts(".5"));
        assertFalse(number.accepts("-2"));
        assertTrue(DatapointProperty.of("spin", Kind.SIGNED_NUMBER, "Spin", "Turns it").accepts("-2"));
        assertFalse(number.accepts("1.5.2"));
        assertFalse(number.accepts("big"));
        final DatapointProperty color = DatapointProperty.of("color", Kind.COLOR, "Colour", "Tints it");
        assertTrue(color.accepts("#ff8800,flame=red"));
        assertFalse(color.accepts("flame="));
        assertFalse(TYPES.get(1).property("type").accepts("pirate"));
    }

    @Test
    @DisplayName("survives the file that the build server reads")
    void file(@TempDir Path folder) throws Exception {
        final Path file = folder.resolve("types.json");
        DatapointTypes.main(new String[]{file.toString(), DatapointTypeTest.class.getName()});
        assertEquals(TYPES, DatapointTypes.read(Files.newBufferedReader(file)));

        assertThrows(IllegalArgumentException.class, () -> DatapointTypes.main(new String[]{
                file.toString(), DatapointTypeTest.class.getName(), DatapointTypeTest.class.getName()}));
    }

    @Test
    @DisplayName("offers its properties in Mapper's editor, without the one its name holds")
    void mapperTags() {
        final TagRegistry registry = new TagRegistry();
        MapperTags.register(registry, TYPES);
        assertTrue(registry.match("ship_berth", "id:north").isPresent());
        assertTrue(registry.match("shops:farmer", "size:1.2").isPresent());
        assertFalse(registry.match("shops:farmer", "size:big").isPresent());
        assertFalse(registry.match("shops:farmer", "type:farmer").isPresent());
        assertTrue(registry.match("anything", "hidden").isPresent());
    }
}
