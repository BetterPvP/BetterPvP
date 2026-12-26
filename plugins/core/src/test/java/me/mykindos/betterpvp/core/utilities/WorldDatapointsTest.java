package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.datapoints.DatapointFiles;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The datapoints of a world")
class WorldDatapointsTest {

    @TempDir
    private Path folder;

    private final World world = mock(World.class);

    @BeforeEach
    void setUp() throws IOException {
        when(world.getName()).thenReturn("spawn");
        when(world.getWorldFolder()).thenReturn(folder.toFile());
        DatapointFiles.write(folder, List.of(new PointRegion("dock", new Location(null, 1, 2, 3))));
    }

    private static List<String> names(Optional<List<Region>> datapoints) {
        return datapoints.orElseThrow().stream().map(Region::getName).toList();
    }

    @Test
    @DisplayName("are read from its folder")
    void read() throws IOException {
        assertFalse(WorldDatapoints.isBuildWorld(world));
        assertEquals(List.of("dock"), names(WorldDatapoints.readRegions(world)));
        Files.writeString(folder.resolve(DatapointFiles.METADATA), "{\"name\": \"Spawn\"}");
        assertEquals(List.of("dock"), names(WorldDatapoints.readRegions(world)));
    }

    @Test
    @DisplayName("are only there for builders while its game mode is Build")
    void buildWorld() throws IOException {
        Files.writeString(folder.resolve(DatapointFiles.METADATA), "{\"name\": \"Spawn\", \"gameMode\": \"build\"}");
        assertTrue(WorldDatapoints.isBuildWorld(world));
        assertTrue(WorldDatapoints.readRegions(world).isEmpty());
        assertEquals(List.of("dock"), names(WorldDatapoints.readRegionsForEditing(world)));
    }

    @Test
    @DisplayName("count as none when a file is broken or missing, so the world still loads")
    void broken() throws IOException {
        Files.writeString(folder.resolve(DatapointFiles.METADATA), "{");
        Files.writeString(folder.resolve(DatapointFiles.DATAPOINTS), "[{");
        assertTrue(WorldDatapoints.readRegions(world).isEmpty());
        Files.delete(folder.resolve(DatapointFiles.DATAPOINTS));
        assertTrue(WorldDatapoints.readRegions(world).isEmpty());
    }
}
