package me.mykindos.betterpvp.datapoints;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * {@code dataPoints.json} and {@code new.json} beside this test were written by Mapper 2.0.1, the plugin that made the
 * first datapoints, and hold every shape.
 */
class DatapointFilesTest {

    private static final UUID ID = UUID.fromString("4b1d0000-0000-4000-8000-000000000001");

    private static final String UNKNOWN_SHAPE = """
            [{"@ctype": "SphereRegion", "name": "new", "radius": 4},
             {"@ctype": "PointRegion", "id": "00000000-0000-0000-0000-000000000001", "name": "old", "shine": true,
              "location": {"x": 1, "y": 2, "z": 3}, "options": {"color": "RED", "tags": [], "glow": 1}}]""";

    private static final String UNKNOWN_FIELD = """
            [{"@ctype": "PointRegion", "id": "00000000-0000-0000-0000-000000000001", "name": "old", "shine": {"a": [1]},
              "location": {"x": 1, "y": 2, "z": 3}, "options": {"color": "RED", "tags": []}}]""";

    private static final String NO_NAME = """
            [{"@ctype": "PointRegion", "location": {"x": 1, "y": 2, "z": 3}, "options": {"color": "RED", "tags": []}}]""";

    @TempDir
    private Path world;

    private static String sample(String name) throws IOException {
        try (InputStream file = Objects.requireNonNull(DatapointFilesTest.class.getResourceAsStream(name))) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static InputStream json(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    private String written() throws IOException {
        return Files.readString(world.resolve(DatapointFiles.DATAPOINTS));
    }

    @Test
    void writesBackWhatMapperWrote() throws IOException {
        final List<Region> datapoints = DatapointFiles.read(json(sample("dataPoints.json")));
        assertEquals(Region.RegionType.values().length, datapoints.stream().map(Region::getType).distinct().count());

        DatapointFiles.write(world, datapoints);

        assertEquals(sample("dataPoints.json"), written());
    }

    @Test
    void writesNewDatapointsTheWayMapperDid() throws IOException {
        final World castle = mock(World.class);
        final Location at = new Location(castle, 0.1, -64, 1e7 + 0.5, 33.3f, -12.5f);
        final Location other = new Location(castle, -4, 70.25, 8);
        final RegionOptions options = RegionOptions.builder().color(RegionColor.BLUE).tags(new LinkedHashSet<>(List.of("route:market", "talks"))).build();
        final CuboidRegion box = new CuboidRegion(ID, "box", other, at, options);

        DatapointFiles.write(world, List.of(new PointRegion(ID, "point", at, options),
                new PerspectiveRegion(ID, "npc", at, options, 33.3f, -12.5f), box,
                new PolygonRegion(ID, "polygon", List.of(box), options), new PathRegion(ID, "path", List.of(at, other), options)));

        assertEquals(sample("new.json"), written());
    }

    @Test
    void writesNone() throws IOException {
        DatapointFiles.write(world, List.of());

        assertTrue(DatapointFiles.readAll(world).isEmpty());
    }

    @Test
    void hasNoneWithoutAFile() throws IOException {
        assertTrue(DatapointFiles.readAll(world).isEmpty());
    }

    @Test
    void leavesOutWhatItDoesNotKnow() throws IOException {
        final List<Region> datapoints = DatapointFiles.read(json(UNKNOWN_SHAPE));

        assertEquals(List.of("old"), datapoints.stream().map(Region::getName).toList());
        assertEquals(RegionColor.RED, datapoints.getFirst().getOptions().getColor());
    }

    @Test
    void readsWhatItWroteToChangeIt() throws IOException {
        DatapointFiles.write(world, DatapointFiles.read(json(sample("dataPoints.json"))));
        final String before = written();

        DatapointFiles.write(world, DatapointFiles.readAll(world));

        assertEquals(before, written());
    }

    @Test
    void refusesAPlaceThatIsNotANumber() {
        for (String x : List.of("null", "\"12,5\"", "{}")) {
            assertThrows(IOException.class, () -> DatapointFiles.read(json(UNKNOWN_FIELD.replace("\"x\": 1", "\"x\": " + x))), x);
        }
    }

    @Test
    void refusesToChangeAFileItWouldLoseSomethingOf() throws IOException {
        for (String content : List.of(UNKNOWN_SHAPE, UNKNOWN_FIELD, NO_NAME, "[null]", "[] []",
                "[{\"@ctype\": \"PointRegion\"", "", "null", "{}")) {
            Files.writeString(world.resolve(DatapointFiles.DATAPOINTS), content);

            assertThrows(IOException.class, () -> DatapointFiles.readAll(world), content);
            assertEquals(content, written());
        }
    }

    @Test
    void keepsTheOldFileWhenWritingFails() throws IOException {
        DatapointFiles.write(world, DatapointFiles.read(json(sample("dataPoints.json"))));
        final String before = written();
        final List<Region> broken = List.of(new PointRegion("broken", new Location(null, 0, 0, 0)) {
            @Override
            public String getName() {
                throw new IllegalStateException();
            }
        });

        assertThrows(IOException.class, () -> DatapointFiles.write(world, broken));
        assertEquals(before, written());
    }

    @Test
    void readsMetadata() throws IOException {
        final MapMetadata metadata = DatapointFiles.readMetadata(json("""
                {"name":"Sunken Ruins","authors":["4b1d0000-0000-4000-8000-000000000001"],"gameMode":"Domination","maxHeight":80}"""));

        assertEquals(MapMetadata.builder().name("Sunken Ruins").authors(Set.of(ID)).gameMode("Domination").maxHeight(80).build(), metadata);
    }

    @Test
    void metadataNeedsNoField() throws IOException {
        final MapMetadata metadata = DatapointFiles.readMetadata(json("{\"newer\": 1}"));

        assertNull(metadata.getGameMode());
        assertEquals(100, metadata.getMaxHeight());
        assertThrows(IOException.class, () -> DatapointFiles.readMetadata(json("{")));
    }
}
