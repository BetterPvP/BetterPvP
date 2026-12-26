package me.mykindos.betterpvp.core.world.content;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.utilities.WorldDatapoints;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * One bad piece of content, scene object or region contributor costs only itself: the rest of the world's content
 * still loads, and the zones content declares are registered while it is loaded and removed with it.
 */
@DisplayName("World content failing in isolation")
class WorldContentIsolationTest {

    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<WorldDatapoints> mapper;
    private final List<World> worlds = new ArrayList<>();
    private final ZoneManager zones = mock(ZoneManager.class);
    private World world;
    private WorldContentService service;

    @BeforeEach
    void setUp() {
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getWorlds).thenReturn(worlds);
        mapper = Mockito.mockStatic(WorldDatapoints.class);
        mapper.when(() -> WorldDatapoints.isBuildWorld(any())).thenReturn(false);
        mapper.when(() -> WorldDatapoints.readRegions(any())).thenReturn(Optional.empty());
        world = mock(World.class);
        when(world.getName()).thenReturn("world");
        worlds.add(world);
        // The scene registry needs packetevents, which isn't on the test classpath, and no scene object gets that far.
        service = new WorldContentService(zones, null);
    }

    @AfterEach
    void tearDown() {
        mapper.close();
        bukkit.close();
    }

    private void register(WorldContent... content) {
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        when(plugin.getReloadables()).thenReturn(new ArrayList<>());
        when(plugin.getName()).thenReturn("Test");
        service.register(plugin, new WorldContentBinding(WorldSelector.any(), () -> List.of(content)));
    }

    /** Counts its installs, and declares the zones it is given. */
    private static final class Counting implements WorldContent {
        private final AtomicInteger installs = new AtomicInteger();
        private final List<Zone> zones;

        private Counting(Zone... zones) {
            this.zones = List.of(zones);
        }

        @Override
        public @NotNull List<Zone> zones(@NotNull World world, @NotNull RegionIndex regions) {
            return zones;
        }

        @Override
        public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
            installs.incrementAndGet();
        }
    }

    @Test
    @DisplayName("zones content declares are registered on load and unregistered when the world goes")
    void zonesComeAndGo() {
        final Zone zone = mock(Zone.class);
        final Counting content = new Counting(zone);
        register(content);

        service.start();
        verify(zones).register(zone);
        assertEquals(1, content.installs.get());

        service.unloadWorld(world);
        verify(zones).unregister(zone);
    }

    @Test
    @DisplayName("content that throws while loading costs only itself")
    void brokenContent() {
        final WorldContent broken = new WorldContent() {
            @Override
            public @NotNull List<Zone> zones(@NotNull World world, @NotNull RegionIndex regions) {
                throw new IllegalStateException("bad data-point");
            }
        };
        final Counting healthy = new Counting();
        register(broken, healthy);

        service.start();

        assertEquals(1, healthy.installs.get());
    }

    @Test
    @DisplayName("a scene object that fails to load costs only itself, and the content's own install still runs")
    void brokenSceneObject() {
        final SceneSpawn spawn = mock(SceneSpawn.class);
        when(spawn.getObject()).thenThrow(new IllegalStateException("no body"));
        when(spawn.getAnchor()).thenReturn(new Location(world, 1, 2, 3));
        final AtomicInteger installs = new AtomicInteger();
        register(new WorldContent() {
            @Override
            public @NotNull List<SceneSpawn> sceneObjects(@NotNull World world, @NotNull RegionIndex regions) {
                return List.of(spawn);
            }

            @Override
            public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
                installs.incrementAndGet();
            }
        });

        service.start();

        assertEquals(1, installs.get());
        verify(zones, never()).register(any());
    }

    @Test
    @DisplayName("a region contributor that throws doesn't stop the others or the content")
    void brokenContributor() {
        final AtomicInteger contributed = new AtomicInteger();
        service.registerRegions((world, authored) -> {
            throw new IllegalStateException("broken");
        });
        service.registerRegions((world, authored) -> {
            contributed.incrementAndGet();
            return List.of();
        });
        final Counting content = new Counting();
        register(content);

        service.start();

        assertEquals(1, contributed.get());
        assertEquals(1, content.installs.get());
    }

    @Test
    @DisplayName("a world loading before the server has started gets nothing yet")
    void notStarted() {
        final Counting content = new Counting();
        register(content);

        service.loadWorld(world);

        assertEquals(0, content.installs.get());
    }
}
