package me.mykindos.betterpvp.game.framework.model.world;

import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.datapoints.MapMetadata;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class MappedWorldTest {

    @TempDir
    Path container;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock(new ServerMock() {
            @Override
            public File getWorldContainer() {
                return container.toFile();
            }
        });
        server.addWorld(new WorldMock() {
            @Override
            public String getName() {
                return "arena";
            }

            @Override
            public Path getWorldPath() {
                return container.resolve("arena");
            }
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aLoadedWorldIsNotDeletedOrExtractedAgain() throws IOException {
        final File region = new File(UtilWorld.getImportFolder("arena"), "region/r.0.0.mca");
        Files.createDirectories(region.getParentFile().toPath());
        Files.writeString(region.toPath(), "in use");
        // The zip doesn't exist, so an extract would fail
        final MappedWorld world = new MappedWorld(container.resolve("arena.zip").toFile(), mock(MapMetadata.class),
                List.of(), null);

        world.createWorld();
        world.createWorld();

        assertTrue(region.isFile());
    }
}
