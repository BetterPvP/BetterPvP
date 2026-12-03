package me.mykindos.betterpvp.core.cutscene;

import me.mykindos.betterpvp.core.Core;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Where a viewer stood before a cutscene, kept on disk so a crash mid-scene still puts them back. */
class CutsceneOriginStoreTest {

    @TempDir
    private Path folder;
    private final Core core = mock(Core.class);
    private World world;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("harbour");
        when(core.getDataFolder()).thenReturn(folder.toFile());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void anOriginSurvivesARestartExactly() {
        final UUID viewer = UUID.randomUUID();
        new CutsceneOriginStore(core).put(CutsceneOrigin.capture(viewer, "tour",
                new Location(world, 10.5, 64, -3.25, 90f, -12.5f), GameMode.ADVENTURE));

        final Optional<CutsceneOrigin> read = new CutsceneOriginStore(core).get(viewer);

        final CutsceneOrigin origin = read.orElseThrow();
        assertEquals("tour", origin.getCutscene());
        assertEquals(new Location(world, 10.5, 64, -3.25, 90f, -12.5f), origin.toLocation());
        assertEquals(GameMode.ADVENTURE, origin.toGameMode());
    }

    @Test
    void removingAnOriginForgetsItOnDiskToo() {
        final UUID viewer = UUID.randomUUID();
        final CutsceneOriginStore store = new CutsceneOriginStore(core);
        store.put(CutsceneOrigin.capture(viewer, "tour", new Location(world, 0, 64, 0), GameMode.SURVIVAL));

        store.remove(viewer);

        assertTrue(store.get(viewer).isEmpty());
        assertTrue(new CutsceneOriginStore(core).get(viewer).isEmpty());
    }

    @Test
    void anOriginInAWorldThatIsGoneHasNoLocation() {
        final CutsceneOrigin origin = new CutsceneOrigin(UUID.randomUUID(), "tour", "unloaded", 0, 0, 0, 0, 0, "SURVIVAL");

        assertNull(origin.toLocation());
    }
}
