package me.mykindos.betterpvp.core.cutscene.camera;

import me.mykindos.betterpvp.core.Core;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** The display entity a viewer spectates through during a cutscene, and how it moves. */
class CameraMarkerTest {

    private ServerMock server;
    private World world;
    private PlayerMock viewer;
    private MockedStatic<JavaPlugin> plugins;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("scenes");
        viewer = server.addPlayer();
        viewer.setGameMode(GameMode.SURVIVAL);
        // The marker looks Core up by class to schedule the spectate, which a test server can't do
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        plugins = mockStatic(JavaPlugin.class);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    void theCameraIsAQuietTemporaryDisplayWhereTheShotStarts() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));
        final ItemDisplay camera = marker.getEntity();

        assertFalse(camera.isPersistent());
        assertFalse(camera.hasGravity());
        assertTrue(camera.isSilent());
        assertTrue(camera.isInvulnerable());
        assertEquals(1, camera.getTeleportDuration());
        assertEquals(new Location(world, 1, 80, 2).toVector(), marker.getLocation().toVector());
    }

    @Test
    void attachingPutsTheViewerInSpectatorAndOnTheCameraAFewTicksLater() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));

        marker.attach(viewer);
        assertEquals(GameMode.SPECTATOR, viewer.getGameMode());
        assertEquals(marker.getLocation().toVector(), viewer.getLocation().toVector());
        assertNull(viewer.getSpectatorTarget(), "the client has to load the camera before it can be spectated");

        server.getScheduler().performTicks(5);
        assertSame(marker.getEntity(), viewer.getSpectatorTarget());
    }

    @Test
    void aViewerWhoLeftSpectatorBeforeTheDelayIsLeftAlone() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));
        marker.attach(viewer);
        viewer.setGameMode(GameMode.SURVIVAL);

        server.getScheduler().performTicks(5);

        assertNull(viewer.getSpectatorTarget());
    }

    @Test
    void reattachingPullsAStrayViewerBackOntoTheCamera() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));
        marker.attach(viewer);
        server.getScheduler().performTicks(5);

        marker.reattach(viewer);
        assertSame(marker.getEntity(), viewer.getSpectatorTarget(), "already on it, nothing to do");

        viewer.setGameMode(GameMode.CREATIVE);
        marker.reattach(viewer);
        server.getScheduler().performTicks(5);
        assertEquals(GameMode.SPECTATOR, viewer.getGameMode());
        assertSame(marker.getEntity(), viewer.getSpectatorTarget());
    }

    @Test
    void posesMoveTheCameraAndASnapDoesNotGlide() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));

        marker.apply(new CameraPose(10, 90, 10, 45, 10));
        assertEquals(new Location(world, 10, 90, 10).toVector(), marker.getLocation().toVector());
        assertEquals(45, marker.getLocation().getYaw());

        marker.snap(new CameraPose(-5, 70, 3, 0, 0));
        assertEquals(new Location(world, -5, 70, 3).toVector(), marker.getLocation().toVector());
        assertEquals(1, marker.getEntity().getTeleportDuration(), "the glide is back on for the next pose");
    }

    @Test
    void releasingLetsTheViewerGoAndFreezesTheCamera() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));
        marker.attach(viewer);
        server.getScheduler().performTicks(5);

        marker.release(viewer);
        marker.apply(new CameraPose(10, 90, 10, 0, 0));
        marker.snap(new CameraPose(10, 90, 10, 0, 0));
        viewer.setGameMode(GameMode.SURVIVAL);
        marker.reattach(viewer);

        assertNull(viewer.getSpectatorTarget());
        assertEquals(GameMode.SURVIVAL, viewer.getGameMode());
        assertEquals(new Location(world, 1, 80, 2).toVector(), marker.getLocation().toVector());
    }

    @Test
    void releasingAViewerOnAnotherTargetLeavesThatTarget() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));
        final CameraMarker other = new CameraMarker(new Location(world, 1, 80, 2));
        viewer.setGameMode(GameMode.SPECTATOR);
        viewer.setSpectatorTarget(other.getEntity());

        marker.release(viewer);

        assertSame(other.getEntity(), viewer.getSpectatorTarget());
    }

    @Test
    void removingDespawnsTheCameraOnce() {
        final CameraMarker marker = new CameraMarker(new Location(world, 1, 80, 2));

        marker.remove();
        marker.remove();
        marker.apply(new CameraPose(10, 90, 10, 0, 0));

        assertFalse(marker.getEntity().isValid());
    }
}
