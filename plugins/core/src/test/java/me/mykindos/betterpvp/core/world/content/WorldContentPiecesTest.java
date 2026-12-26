package me.mykindos.betterpvp.core.world.content;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.world.construction.BuildZones;
import me.mykindos.betterpvp.core.world.construction.FitCheck;
import me.mykindos.betterpvp.core.world.mapper.RegionIndex;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import org.bukkit.Location;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.InOrder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("World content pieces")
class WorldContentPiecesTest {

    private ServerMock server;
    private WorldMock world;

    @BeforeEach
    void setUp() {
        // Mapper's regions log through Bukkit, so a server has to exist
        server = MockBukkit.mock();
        world = server.addSimpleWorld("island");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Nested
    @DisplayName("a content scope")
    class Scope {

        private final ZoneManager zones = mock(ZoneManager.class);
        private final WorldContentScope scope = new WorldContentScope(zones, mock(SceneObjectRegistry.class));

        @Test
        @DisplayName("registers its zones and keeps the objects it adopts")
        void holds() {
            final Zone zone = mock(Zone.class);
            final SceneObject object = mock(SceneObject.class);

            scope.add(zone);
            assertSame(object, scope.adopt(object));

            verify(zones).register(zone);
            assertEquals(1, scope.zoneCount());
            assertEquals(1, scope.objectCount());
        }

        @Test
        @DisplayName("releasing runs its hooks first, then removes its objects and zones, only once")
        void release() {
            final Zone zone = mock(Zone.class);
            final SceneObject object = mock(SceneObject.class);
            final Runnable hook = mock(Runnable.class);
            scope.add(zone);
            scope.adopt(object);
            scope.onRelease(hook);

            scope.release();
            scope.release();

            final InOrder order = inOrder(hook, object, zones);
            order.verify(hook).run();
            order.verify(object).remove();
            order.verify(zones).unregister(zone);
            verify(hook, times(1)).run();
            assertTrue(scope.isReleased());
        }

        @Test
        @DisplayName("a failing hook doesn't stop the rest of the release")
        void failingHook() {
            final SceneObject object = mock(SceneObject.class);
            scope.adopt(object);
            scope.onRelease(() -> {
                throw new IllegalStateException("broken");
            });

            scope.release();

            verify(object).remove();
        }

        @Test
        @DisplayName("nothing can be added once it's released")
        void closedAfterRelease() {
            scope.release();

            assertThrows(IllegalStateException.class, () -> scope.add(mock(Zone.class)));
            assertThrows(IllegalStateException.class, () -> scope.adopt(mock(SceneObject.class)));
            assertThrows(IllegalStateException.class, () -> scope.onRelease(() -> { }));
        }
    }

    @Nested
    @DisplayName("factory spawn points")
    class SpawnPoints {

        private final SceneObjectFactory factory = mock(SceneObjectFactory.class);
        private final WorldContentScope scope = new WorldContentScope(mock(ZoneManager.class), mock(SceneObjectRegistry.class));

        @Test
        @DisplayName("each perspective point with the prefix spawns its lower-cased type there, and the scope keeps it")
        void spawns() {
            final SceneObject crate = mock(SceneObject.class);
            when(factory.spawnDefault(any(), eq("crate"))).thenReturn(crate);
            final RegionIndex regions = RegionIndex.of(world, List.of(
                    new PerspectiveRegion("prop:Crate", new Location(world, 3, 64, 4)),
                    new PointRegion("prop:barrel", new Location(world, 5, 64, 5)),
                    new PerspectiveRegion("npc:guard", new Location(world, 6, 64, 6))));

            new FactorySpawnPoints("prop", factory).install(world, regions, scope);

            verify(factory).spawnDefault(new Location(world, 3, 64, 4), "crate");
            verify(factory, times(1)).spawnDefault(any(), anyString());
            assertEquals(1, scope.objectCount());
        }

        @Test
        @DisplayName("a point that spawns nothing, or fails to, is skipped")
        void skipsFailures() {
            when(factory.spawnDefault(any(), eq("missing"))).thenReturn(null);
            when(factory.spawnDefault(any(), eq("broken"))).thenThrow(new IllegalStateException("no model"));
            final RegionIndex regions = RegionIndex.of(world, List.of(
                    new PerspectiveRegion("prop:missing", new Location(world, 1, 64, 1)),
                    new PerspectiveRegion("prop:broken", new Location(world, 2, 64, 2))));

            new FactorySpawnPoints("prop", factory).install(world, regions, scope);

            verify(factory, times(2)).spawnDefault(any(), anyString());
            assertEquals(0, scope.objectCount());
        }
    }

    @Test
    @DisplayName("every build_zone box becomes a build zone named after its world and region")
    void buildZones() {
        final CuboidRegion box = new CuboidRegion(FitCheck.BUILD_ZONE, new Location(world, 0, 60, 0),
                new Location(world, 10, 80, 10));
        final RegionIndex regions = RegionIndex.of(world, List.of(box,
                new PointRegion(FitCheck.BUILD_ZONE, new Location(world, 50, 64, 50)),
                new CuboidRegion("arena", new Location(world, 0, 60, 0), new Location(world, 5, 70, 5))));

        final List<Zone> zones = new BuildZones().zones(world, regions);

        assertEquals(1, zones.size());
        final Zone zone = zones.getFirst();
        assertEquals("core:build_zone_island_" + box.getId().toString().toLowerCase(), zone.getKey().asString());
        assertTrue(zone.getTags().contains(FitCheck.BUILD_ZONE));
        assertTrue(zone.getBounds().contains(new Location(world, 5, 70, 5)));
        assertFalse(zone.getBounds().contains(new Location(world, 20, 70, 5)));
    }

    @Test
    @DisplayName("the content listener starts with the server, follows worlds loading and unloading, and drops a disabled plugin's content")
    void listener() {
        final WorldContentService service = mock(WorldContentService.class);
        final WorldContentListener listener = new WorldContentListener(service);
        final BPvPPlugin owner = mock(BPvPPlugin.class);
        final List<Plugin> disabled = new ArrayList<>(List.of(owner, mock(Plugin.class)));

        listener.onServerStart(mock(ServerStartEvent.class));
        listener.onWorldLoad(new WorldLoadEvent(world));
        listener.onWorldUnload(new WorldUnloadEvent(world));
        for (Plugin plugin : disabled) {
            listener.onPluginDisable(new PluginDisableEvent(plugin));
        }

        verify(service).start();
        verify(service).loadWorld(world);
        verify(service).unloadWorld(world);
        verify(service).release(owner);
        verify(service, times(1)).release(any());
    }
}
