package me.mykindos.betterpvp.core.cutscene;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.camera.CameraPose;
import me.mykindos.betterpvp.core.cutscene.hud.CutsceneHud;
import me.mykindos.betterpvp.core.cutscene.signal.Signal;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import me.mykindos.betterpvp.core.cutscene.skip.SkipPolicy;
import me.mykindos.betterpvp.core.cutscene.skip.SkipScope;
import me.mykindos.betterpvp.core.quest.conversation.ConversationDefinition;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.conversation.Conversations;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Every way out of a scene has to hand the viewer's own camera back, including from the middle of a question. */
@DisplayName("Leaving a cutscene gives the viewer their body and camera back")
class CutsceneReleaseTest {

    private ServerMock server;
    private PlayerMock player;
    private Location origin;
    private Map<UUID, CutsceneOrigin> saved;
    private ConversationManager conversations;
    private CutsceneManager manager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final World world = server.addSimpleWorld("scenes");
        player = new Viewer(server);
        server.addPlayer(player);
        origin = new Location(world, 10, 70, 10, 90, 0);
        player.teleport(origin);
        player.setGameMode(GameMode.SURVIVAL);

        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");

        final CameraMarkers cameraMarkers = mock(CameraMarkers.class);
        when(cameraMarkers.pose(any(), anyString())).thenReturn(Optional.of(new CameraPose(0, 100, 0, 0, 0)));

        saved = new HashMap<>();
        final CutsceneOriginStore origins = mock(CutsceneOriginStore.class);
        doAnswer(invocation -> {
            final CutsceneOrigin stored = invocation.getArgument(0);
            saved.put(stored.getViewer(), stored);
            return null;
        }).when(origins).put(any());
        when(origins.get(any())).thenAnswer(invocation -> Optional.ofNullable(saved.get(invocation.<UUID>getArgument(0))));
        doAnswer(invocation -> saved.remove(invocation.<UUID>getArgument(0))).when(origins).remove(any());

        conversations = mock(ConversationManager.class);
        when(conversations.start(any(), any(ConversationDefinition.class), any())).thenAnswer(invocation -> {
            talking(true);
            return true;
        });
        doAnswer(invocation -> {
            endDialogue();
            return null;
        }).when(conversations).end(any());
        doAnswer(invocation -> {
            endDialogue();
            return null;
        }).when(conversations).fastForward(any());

        manager = new CutsceneManager(core, mock(CutsceneRegistry.class), cameraMarkers, origins,
                mock(CutsceneViewStore.class), conversations, mock(CutsceneHud.class),
                mock(QuestPrimitiveHandlers.class));
        server.getPluginManager().registerEvents(manager, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("declining the question")
    void declined() {
        askQuestion();

        endDialogue();
        server.getScheduler().performTicks(1);

        assertGivenBack();
    }

    @Test
    @DisplayName("answering the question and watching to the end")
    void watchedToTheEnd() {
        askQuestion();

        manager.session(player).orElseThrow().emit(Signal.response("greet", "show_me"));
        endDialogue();
        server.getScheduler().performTicks(60);

        assertGivenBack();
    }

    @Test
    @DisplayName("stopping while the question is up")
    void stoppedDuringQuestion() {
        askQuestion();

        manager.stop(player);

        assertGivenBack();
    }

    @Test
    @DisplayName("stopping while the camera is moving")
    void stoppedDuringShot() {
        assertTrue(manager.start(player, tour()));
        server.getScheduler().performTicks(10);
        assertNotNull(player.getSpectatorTarget());

        manager.stop(player);

        assertGivenBack();
    }

    @Test
    @DisplayName("skipping the scene while the question is up")
    void skippedDuringQuestion() {
        askQuestion();

        assertTrue(manager.skip(player, SkipScope.CUTSCENE));

        assertGivenBack();
    }

    @Test
    @DisplayName("skipping shot by shot")
    void skippedShotByShot() {
        askQuestion();
        endDialogue();

        assertTrue(manager.skip(player, SkipScope.BEAT));
        server.getScheduler().performTicks(3);
        assertTrue(manager.skip(player, SkipScope.BEAT));

        assertGivenBack();
    }

    @Test
    @DisplayName("quitting while the question is up, then rejoining")
    void rejoined() {
        askQuestion();
        manager.onQuit(new PlayerQuitEvent(player, (String) null));
        // A rejoining client starts on its own camera, in the game mode the quit saved
        ((Viewer) player).camera = null;

        manager.onJoin(new PlayerJoinEvent(player, (String) null));
        server.getScheduler().performTicks(3);

        assertGivenBack();
    }

    private void askQuestion() {
        assertTrue(manager.start(player, tour()));
        server.getScheduler().performTicks(10);
        when(conversations.isAwaitingChoice(player)).thenReturn(true);
        server.getScheduler().performTicks(2);
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertNotNull(player.getSpectatorTarget(), "the shot is held while the question is up");
    }

    private void endDialogue() {
        when(conversations.isAwaitingChoice(player)).thenReturn(false);
        talking(false);
    }

    private void talking(boolean talking) {
        when(conversations.inConversation(player)).thenReturn(talking);
    }

    private void assertGivenBack() {
        // Anything the scene scheduled has to leave the viewer alone too
        server.getScheduler().performTicks(10);
        assertFalse(manager.isWatching(player));
        assertNull(player.getSpectatorTarget());
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertEquals(origin.toVector(), player.getLocation().toVector());
        assertEquals(origin.getYaw(), player.getLocation().getYaw());
        assertFalse(player.isInvisible());
        assertFalse(player.isInvulnerable());
        assertTrue(player.hasGravity());
        assertTrue(saved.isEmpty());
    }

    private static Cutscene tour() {
        return Cutscene.builder("tour")
                .skip(SkipPolicy.all())
                .dialogue(Conversations.builder("tour")
                        .node("greet", node -> node.body("Want the tour?"))
                        .build())
                .camera(camera -> camera
                        .shot("opening", shot -> shot.cut().until(Signal.response("greet", "show_me")))
                        .shot("closing", shot -> shot.cut().hold(1)))
                .build();
    }

    /** Handles its camera as a real server does, where leaving a target can be refused, even by a game mode change. */
    private static final class Viewer extends PlayerMock {

        private Entity camera;

        private Viewer(ServerMock server) {
            super(server, "Viewer");
        }

        @Override
        public Entity getSpectatorTarget() {
            return camera;
        }

        @Override
        public void setSpectatorTarget(Entity target) {
            super.setSpectatorTarget(target);
            moveCamera(target);
        }

        @Override
        public void setGameMode(GameMode mode) {
            final boolean changed = mode != getGameMode();
            super.setGameMode(mode);
            if (changed && mode != GameMode.SPECTATOR) {
                moveCamera(null);
            }
        }

        private void moveCamera(Entity target) {
            if (target == null && camera != null && !new PlayerStopSpectatingEntityEvent(this, camera).callEvent()) {
                return;
            }
            camera = target;
        }
    }
}
