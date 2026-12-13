package me.mykindos.betterpvp.game.framework.listener.state;

import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.model.attribute.GameAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.RequiredPlayersAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.global.StartPausedAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.global.StartingCountdownAttribute;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * When a match starts counting down and when it stops: the countdown starts once enough players are in and starting
 * isn't paused, and falls back to waiting when players leave or someone pauses it.
 */
@DisplayName("Starting a match")
class TransitionRulesTest {

    private final PlayerController playerController = mock(PlayerController.class);
    private final Map<Player, Participant> participants = new HashMap<>();
    private ServerMock server;
    private GamePlugin plugin;
    private ServerController controller;
    private StartPausedAttribute paused;
    private RequiredPlayersAttribute required;
    private TransitionHandler handler;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getDescription()).thenReturn(new PluginDescriptionFile("Game", "1.0", "game.Main"));
        // A stand-in plugin has no loader of its own, so it borrows a mock plugin's to register its listeners
        final PluginLoader loader = MockBukkit.createMockPlugin().getPluginLoader();
        when(plugin.getPluginLoader()).thenReturn(loader);
        when(playerController.getParticipants()).thenAnswer(call -> Map.copyOf(participants));

        paused = create(StartPausedAttribute.class);
        required = create(RequiredPlayersAttribute.class);
        required.setValue(2);
        final Domination game = mock(Domination.class, RETURNS_DEEP_STUBS);
        final var configuration = game.getConfiguration();
        doReturn(required).when(configuration).getRequiredPlayersAttribute();

        controller = TestServerControllers.create();
        handler = new TransitionHandler(plugin, controller, playerController, create(StartingCountdownAttribute.class),
                paused);
        controller.setGame(game);
    }

    @AfterEach
    void tearDown() {
        // The countdown runs on its own timer thread, which would outlive the test
        if (handler != null) {
            handler.cancelCurrentTask();
        }
        // Bukkit's handler lists are static, and unmocking only clears plugins MockBukkit loaded itself
        if (plugin != null) {
            HandlerList.unregisterAll(plugin);
        }
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("counts down once enough players are in")
    void enoughPlayersStartsTheCountdown() {
        players(1);
        assertFalse(handler.checkStateRequirements());
        assertEquals(GameState.WAITING, controller.getCurrentState());

        players(2);
        assertTrue(handler.checkStateRequirements());
        assertEquals(GameState.STARTING, controller.getCurrentState());
    }

    @Test
    @DisplayName("a paused start keeps waiting with enough players, unless the pause is bypassed")
    void pausedStartsWaitUnlessBypassed() {
        paused.setValue(true);
        players(2);

        assertFalse(handler.checkStateRequirements());
        assertEquals(GameState.WAITING, controller.getCurrentState());

        assertTrue(handler.checkStateRequirements(true));
        assertEquals(GameState.STARTING, controller.getCurrentState());
    }

    @Test
    @DisplayName("players leaving during the countdown send it back to waiting")
    void tooFewPlayersStopTheCountdown() {
        players(2);
        handler.checkStateRequirements();

        players(1);

        assertFalse(handler.checkStateRequirements());
        assertEquals(GameState.WAITING, controller.getCurrentState());
    }

    @Test
    @DisplayName("pausing during the countdown sends it back to waiting, and unpausing starts it again")
    void pausingStopsAndUnpausingRestarts() {
        players(2);
        handler.checkStateRequirements();

        paused.setValue(true);
        assertEquals(GameState.WAITING, controller.getCurrentState());

        paused.setValue(false);
        assertEquals(GameState.STARTING, controller.getCurrentState());
    }

    @Test
    @DisplayName("lowering the players a game needs starts the countdown with who is already in")
    void loweringTheRequirementStarts() {
        players(2);
        required.setValue(3);
        handler.checkStateRequirements();
        assertEquals(GameState.WAITING, controller.getCurrentState());

        required.setValue(2);

        assertEquals(GameState.STARTING, controller.getCurrentState());
    }

    private void players(int count) {
        participants.clear();
        for (int i = 0; i < count; i++) {
            participants.put(server.addPlayer(), mock(Participant.class));
        }
    }

    private static <T extends GameAttribute<?>> T create(Class<T> type) throws Exception {
        final Constructor<T> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

}
