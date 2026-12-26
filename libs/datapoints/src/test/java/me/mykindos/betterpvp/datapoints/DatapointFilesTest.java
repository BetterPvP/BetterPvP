package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.brauw.mapper.export.JsonExportStrategy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeAll;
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
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** {@code dataPoints.json} beside this test was written by Mapper 2.0.1 and holds every shape. */
class DatapointFilesTest {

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

    /** Mapper's classes log through Bukkit as soon as they load. */
    @BeforeAll
    static void installServer() {
        if (Bukkit.getServer() == null) {
            final Server server = mock(Server.class);
            when(server.getLogger()).thenReturn(Logger.getLogger("datapoints"));
            when(server.getWorlds()).thenReturn(List.of());
            Bukkit.setServer(server);
        }
    }

    private static InputStream sample() {
        return Objects.requireNonNull(DatapointFilesTest.class.getResourceAsStream("dataPoints.json"));
    }

    private static InputStream json(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    private String written() throws IOException {
        return Files.readString(world.resolve(DatapointFiles.DATAPOINTS));
    }

    @Test
    void readsWhatMapperReads() throws IOException {
        final List<Region> ours = DatapointFiles.read(sample());
        final List<dev.brauw.mapper.region.Region> theirs = new JsonExportStrategy().read(sample());

        assertEquals(Region.RegionType.values().length, ours.stream().map(Region::getType).distinct().count());
        assertEquals(theirs.size(), ours.size());
        for (int i = 0; i < ours.size(); i++) {
            assertSame(theirs.get(i), ours.get(i));
        }
    }

    private static void assertSame(dev.brauw.mapper.region.Region theirs, Region ours) {
        assertEquals(theirs.getType().name(), ours.getType().name());
        assertEquals(theirs.getId(), ours.getId());
        assertEquals(theirs.getName(), ours.getName());
        assertEquals(theirs.getOptions().getColor().name(), ours.getOptions().getColor().name());
        assertEquals(theirs.getOptions().getTags(), ours.getOptions().getTags());
        assertNull(ours.getWorld());
        switch (ours) {
            case PerspectiveRegion perspective -> {
                final var expected = (dev.brauw.mapper.region.PerspectiveRegion) theirs;
                assertEquals(expected.getLocation(), perspective.getLocation());
                assertEquals(expected.getYaw(), perspective.getYaw());
                assertEquals(expected.getPitch(), perspective.getPitch());
            }
            case PointRegion point -> assertEquals(((dev.brauw.mapper.region.PointRegion) theirs).getLocation(), point.getLocation());
            case CuboidRegion box -> {
                assertEquals(((dev.brauw.mapper.region.CuboidRegion) theirs).getMin(), box.getMin());
                assertEquals(((dev.brauw.mapper.region.CuboidRegion) theirs).getMax(), box.getMax());
            }
            case PolygonRegion polygon -> {
                final var expected = ((dev.brauw.mapper.region.PolygonRegion) theirs).getChildren();
                assertEquals(expected.size(), polygon.getChildren().size());
                for (int i = 0; i < expected.size(); i++) {
                    assertSame(expected.get(i), polygon.getChildren().get(i));
                }
            }
            case PathRegion path -> assertEquals(((dev.brauw.mapper.region.PathRegion) theirs).getPoints(), path.getPoints());
            default -> throw new AssertionError(ours);
        }
    }

    @Test
    void writesBackTheBytesThatMapperWritesBack() throws IOException {
        DatapointFiles.write(world, DatapointFiles.read(sample()));

        final JsonExportStrategy mapper = new JsonExportStrategy();
        assertEquals(mapper.serialize(mapper.read(sample())), written());
    }

    @Test
    void writesNewDatapointsTheWayMapperDoes() throws IOException {
        final World castle = mock(World.class);
        final Set<String> tags = new LinkedHashSet<>(List.of("route:market", "talks"));
        final Location at = new Location(castle, 0.1, -64, 1e7 + 0.5, 33.3f, -12.5f);
        final Location other = new Location(castle, -4, 70.25, 8);
        final UUID id = UUID.randomUUID();
        final var theirOptions = dev.brauw.mapper.region.RegionOptions.builder().color(dev.brauw.mapper.region.RegionColor.BLUE).tags(tags).build();
        final RegionOptions options = RegionOptions.builder().color(RegionColor.BLUE).tags(tags).build();
        final var theirBox = new dev.brauw.mapper.region.CuboidRegion(id, "box", other, at, theirOptions);
        final CuboidRegion box = new CuboidRegion(id, "box", other, at, options);

        DatapointFiles.write(world, List.of(new PointRegion(id, "point", at, options),
                new PerspectiveRegion(id, "npc", at, options, 33.3f, -12.5f), box,
                new PolygonRegion(id, "polygon", List.of(box), options), new PathRegion(id, "path", List.of(at, other), options)));

        assertEquals(new JsonExportStrategy().serialize(List.of(new dev.brauw.mapper.region.PointRegion(id, "point", at, theirOptions),
                new dev.brauw.mapper.region.PerspectiveRegion(id, "npc", at, theirOptions, 33.3f, -12.5f), theirBox,
                new dev.brauw.mapper.region.PolygonRegion(id, "polygon", List.of(theirBox), theirOptions),
                new dev.brauw.mapper.region.PathRegion(id, "path", List.of(at, other), theirOptions))), written());
        assertEquals(5, new JsonExportStrategy().read(world.resolve(DatapointFiles.DATAPOINTS).toFile()).size());
    }

    @Test
    void writesNone() throws IOException {
        DatapointFiles.write(world, List.of());

        assertTrue(DatapointFiles.readAll(world).isEmpty());
        assertTrue(new JsonExportStrategy().read(world.resolve(DatapointFiles.DATAPOINTS).toFile()).isEmpty());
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
        DatapointFiles.write(world, DatapointFiles.read(sample()));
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
        DatapointFiles.write(world, DatapointFiles.read(sample()));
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
        final UUID author = UUID.randomUUID();
        final var theirs = new dev.brauw.mapper.metadata.MapMetadata("Sunken Ruins", Set.of(author), "Domination", 80);

        final MapMetadata ours = DatapointFiles.readMetadata(json(new ObjectMapper().writeValueAsString(theirs)));

        assertEquals(MapMetadata.builder().name("Sunken Ruins").authors(Set.of(author)).gameMode("Domination").maxHeight(80).build(), ours);
    }

    @Test
    void metadataNeedsNoField() throws IOException {
        final MapMetadata metadata = DatapointFiles.readMetadata(json("{\"newer\": 1}"));

        assertNull(metadata.getGameMode());
        assertEquals(100, metadata.getMaxHeight());
        assertThrows(IOException.class, () -> DatapointFiles.readMetadata(json("{")));
    }
}
