package me.mykindos.betterpvp.core.cutscene;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarker;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.camera.CameraPose;
import me.mykindos.betterpvp.core.cutscene.hud.CutsceneHud;
import me.mykindos.betterpvp.core.cutscene.signal.Signal;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import me.mykindos.betterpvp.core.cutscene.skip.SkipPolicy;
import me.mykindos.betterpvp.core.quest.conversation.ConversationDefinition;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.conversation.Conversations;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pins what CutsceneManager does with a viewer: taking the camera, giving it back, skips, quits and teleports. */
@DisplayName("Cutscenes")
class CutsceneManagerTest {

    private ServerMock server;
    private World world;
    private PlayerMock player;
    private Location origin;
    private Map<UUID, CutsceneOrigin> saved;
    private MockedConstruction<CameraMarker> markers;
    private CutsceneViewStore views;
    private ConversationManager conversations;
    private CutsceneManager manager;

    @BeforeEach
    void start() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("scenes");
        player = server.addPlayer();
        origin = new Location(world, 10, 70, 10, 90, 0);
        player.teleport(origin);
        player.setGameMode(GameMode.SURVIVAL);

        // The real marker spawns a display entity, which a test server can't show
        markers = Mockito.mockConstruction(CameraMarker.class, (marker, context) ->
                when(marker.getLocation()).thenAnswer(invocation -> ((Location) context.arguments().get(1)).clone()));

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

        views = mock(CutsceneViewStore.class);
        conversations = mock(ConversationManager.class);
        manager = new CutsceneManager(core, mock(CutsceneRegistry.class), cameraMarkers, origins,
                views, conversations, mock(CutsceneHud.class),
                mock(QuestPrimitiveHandlers.class));
    }

    @AfterEach
    void stop() {
        markers.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a scene run to its end gives back the place and game mode the viewer had")
    void runsToTheEnd() {
        assertTrue(manager.start(player, scene(SkipPolicy.none(), 0.5)));
        assertTrue(manager.isWatching(player));
        assertEquals(GameMode.SPECTATOR, player.getGameMode());
        assertTrue(saved.containsKey(player.getUniqueId()));
        final CompletableFuture<Boolean> completion = manager.completion(player);

        server.getScheduler().performTicks(40);

        assertFalse(manager.isWatching(player));
        assertTrue(completion.join());
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertEquals(origin.toVector(), player.getLocation().toVector());
        assertTrue(saved.isEmpty());
    }

    @Test
    @DisplayName("a viewer can't start a second scene while watching one")
    void oneAtATime() {
        assertTrue(manager.start(player, scene(SkipPolicy.none(), 5)));
        assertFalse(manager.start(player, scene(SkipPolicy.none(), 5)));
    }

    @Test
    @DisplayName("quitting mid-scene abandons it, and the next join puts the viewer back")
    void quitAndRejoin() {
        assertTrue(manager.start(player, scene(SkipPolicy.none(), 5)));
        final CompletableFuture<Boolean> completion = manager.completion(player);

        manager.onQuit(new PlayerQuitEvent(player, (String) null));
        assertFalse(manager.isWatching(player));
        assertFalse(completion.join());
        assertTrue(saved.containsKey(player.getUniqueId()));

        manager.onJoin(new PlayerJoinEvent(player, (String) null));
        server.getScheduler().performTicks(3);

        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertEquals(origin.toVector(), player.getLocation().toVector());
        assertTrue(saved.isEmpty());
    }

    @Test
    @DisplayName("holding sneak skips a skippable scene, and is ignored when skipping isn't allowed")
    void skip() {
        assertTrue(manager.start(player, scene(SkipPolicy.all(), 30)));
        final CompletableFuture<Boolean> completion = manager.completion(player);
        player.setSneaking(true);
        server.getScheduler().performTicks(25);

        assertFalse(manager.isWatching(player));
        assertTrue(completion.join());
        assertEquals(GameMode.SURVIVAL, player.getGameMode());

        player.setSneaking(false);
        server.getScheduler().performTicks(2);
        assertTrue(manager.start(player, scene(SkipPolicy.none(), 30)));
        player.setSneaking(true);
        server.getScheduler().performTicks(25);
        assertTrue(manager.isWatching(player));
    }

    @Test
    @DisplayName("stopping a scene ends it as not completed and still gives the viewer back")
    void stopEarly() {
        assertTrue(manager.start(player, scene(SkipPolicy.none(), 30)));
        final CompletableFuture<Boolean> completion = manager.completion(player);

        manager.stop(player);

        assertFalse(manager.isWatching(player));
        assertFalse(completion.join());
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertEquals(origin.toVector(), player.getLocation().toVector());
    }

    @Test
    @DisplayName("a viewer's own spectate teleports are refused while watching, and allowed otherwise")
    void spectateTeleports() {
        final PlayerTeleportEvent spectate = new PlayerTeleportEvent(player, origin, origin.clone().add(5, 0, 0),
                PlayerTeleportEvent.TeleportCause.SPECTATE);
        manager.onTeleport(spectate);
        assertFalse(spectate.isCancelled());

        assertTrue(manager.start(player, scene(SkipPolicy.none(), 30)));
        manager.onTeleport(spectate);
        assertTrue(spectate.isCancelled());

        final PlayerTeleportEvent command = new PlayerTeleportEvent(player, origin, origin.clone().add(5, 0, 0),
                PlayerTeleportEvent.TeleportCause.COMMAND);
        manager.onTeleport(command);
        assertFalse(command.isCancelled());
    }

    @Test
    @DisplayName("declining the dialogue a shot waits on ends the scene there, unwatched, and gives the viewer back")
    void declined() {
        startTalking(tour());
        final CompletableFuture<Boolean> completion = manager.completion(player);
        server.getScheduler().performTicks(20);
        assertTrue(manager.isWatching(player));

        final CutsceneSession session = manager.session(player).orElseThrow();
        answer(session, "not_now");
        when(conversations.inConversation(player)).thenReturn(false);
        server.getScheduler().performTicks(1);

        assertFalse(manager.isWatching(player));
        assertFalse(completion.join());
        assertEquals(0, session.getBeatIndex());
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertEquals(origin.toVector(), player.getLocation().toVector());
        assertTrue(saved.isEmpty());
        verify(views, never()).record(any(), anyString());
    }

    @Test
    @DisplayName("dialogue that ends on the answer a shot waits for leaves the remaining shots to play")
    void dialogueFinished() {
        startTalking(tour());
        final CompletableFuture<Boolean> completion = manager.completion(player);
        server.getScheduler().performTicks(20);

        final CutsceneSession session = manager.session(player).orElseThrow();
        answer(session, "show_me");
        when(conversations.inConversation(player)).thenReturn(false);
        server.getScheduler().performTicks(10);
        assertTrue(manager.isWatching(player));
        assertEquals(1, session.getBeatIndex());

        server.getScheduler().performTicks(40);
        assertFalse(manager.isWatching(player));
        assertTrue(completion.join());
        verify(views).record(player, "tour");
    }

    @Test
    @DisplayName("a scene without a camera ends when its dialogue does")
    void dialogueOnly() {
        startTalking(Cutscene.of(greeting()));
        final CompletableFuture<Boolean> completion = manager.completion(player);
        server.getScheduler().performTicks(20);
        assertTrue(manager.isWatching(player));

        when(conversations.inConversation(player)).thenReturn(false);
        server.getScheduler().performTicks(1);

        assertFalse(manager.isWatching(player));
        assertTrue(completion.join());
    }

    @Test
    @DisplayName("a shot that waits on something the finished dialogue already announced plays on")
    void waitsOnEarlierDialogue() {
        startTalking(Cutscene.builder("tour")
                .dialogue(greeting())
                .camera(camera -> camera
                        .shot("opening", shot -> shot.cut().hold(1))
                        .shot("answered", shot -> shot.cut().until(Signal.nodeEnd("greet")))
                        .shot("closing", shot -> shot.cut().hold(1)))
                .build());
        final CompletableFuture<Boolean> completion = manager.completion(player);
        server.getScheduler().performTicks(5);

        final CutsceneSession session = manager.session(player).orElseThrow();
        answer(session, "show_me");
        when(conversations.inConversation(player)).thenReturn(false);
        server.getScheduler().performTicks(30);
        assertEquals(2, session.getBeatIndex());

        server.getScheduler().performTicks(30);
        assertTrue(completion.join());
    }

    @Test
    @DisplayName("a hold that replaces a shot's wait on the dialogue plays on after it")
    void holdReplacesWait() {
        startTalking(Cutscene.builder("tour")
                .dialogue(greeting())
                .camera(camera -> camera.shot("opening",
                        shot -> shot.cut().until(Signal.response("greet", "show_me")).hold(1)))
                .build());
        server.getScheduler().performTicks(5);

        answer(manager.session(player).orElseThrow(), "not_now");
        when(conversations.inConversation(player)).thenReturn(false);
        server.getScheduler().performTicks(5);
        assertTrue(manager.isWatching(player));
    }

    @Test
    @DisplayName("a scene whose dialogue can't start doesn't start, and gives the viewer back")
    void dialogueRefused() {
        assertFalse(manager.start(player, tour()));

        assertFalse(manager.isWatching(player));
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        verify(views, never()).record(any(), anyString());
    }

    @Test
    @DisplayName("a viewer already in a conversation keeps it, and the scene doesn't start")
    void alreadyTalking() {
        when(conversations.inConversation(player)).thenReturn(true);

        assertFalse(manager.start(player, tour()));

        assertFalse(manager.isWatching(player));
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        verify(conversations, never()).end(player);
    }

    private void startTalking(Cutscene cutscene) {
        when(conversations.start(any(), any(ConversationDefinition.class), any())).thenAnswer(invocation -> {
            when(conversations.inConversation(player)).thenReturn(true);
            return true;
        });
        assertTrue(manager.start(player, cutscene));
    }

    /** What a conversation announces when its only question is answered. */
    private static void answer(CutsceneSession session, String responseId) {
        session.emit(Signal.response("greet", responseId));
        session.emit(Signal.nodeEnd("greet"));
        session.emit(Signal.conversationEnd());
    }

    private static Cutscene tour() {
        return Cutscene.builder("tour")
                .dialogue(greeting())
                .camera(camera -> camera
                        .shot("opening", shot -> shot.cut().until(Signal.response("greet", "show_me")))
                        .shot("closing", shot -> shot.cut().hold(1)))
                .build();
    }

    private static ConversationDefinition greeting() {
        return Conversations.builder("tour")
                .node("greet", node -> node
                        .body("Want the tour?")
                        .response(response -> response.id("show_me").label("Show me.").end())
                        .response(response -> response.id("not_now").label("Not right now.").end()))
                .build();
    }

    private static Cutscene scene(SkipPolicy skip, double holdSeconds) {
        return Cutscene.builder("intro")
                .camera(camera -> camera.shot("one", shot -> shot.cut().hold(holdSeconds)))
                .skip(skip)
                .build();
    }
}
