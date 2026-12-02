package me.mykindos.betterpvp.game.framework.model.player;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantDeathEvent;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantReviveEvent;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantStartSpectatingEvent;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantStopSpectatingEvent;
import me.mykindos.betterpvp.game.framework.state.GameState;
import org.bukkit.GameMode;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Who is playing: spectators and players who left don't count, a spectator for this game only can still be balanced
 * in, and a player's game mode follows the state of the match and whether they are alive.
 */
@DisplayName("Players in a match")
class PlayerControllerTest {

    private final ServerController serverController = mock(ServerController.class);
    private ServerMock server;
    private PlayerController controller;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        controller = new PlayerController(plugin, serverController);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("spectators and players who left aren't participants")
    void spectatorsAndLeaversDontPlay() {
        final PlayerMock playing = register();
        final PlayerMock spectating = register();
        final PlayerMock left = register();
        controller.setSpectating(spectating, controller.getParticipant(spectating), true, false);
        left.disconnect();

        assertEquals(Set.of(playing), controller.getParticipants().keySet());
        assertEquals(Set.of(spectating), controller.getSpectators().keySet());
        assertEquals(3, controller.getEverybody().size());
    }

    @Test
    @DisplayName("only spectators who aren't staying out for the next game count as spectating this game")
    void thisGameSpectatorsCanBeBalancedIn() {
        final PlayerMock forNow = register();
        final PlayerMock forGood = register();
        controller.setSpectating(forNow, controller.getParticipant(forNow), true, false);
        controller.setSpectating(forGood, controller.getParticipant(forGood), true, true);

        assertEquals(Set.of(forNow), controller.getThisGameSpectators().keySet());
        assertTrue(controller.getParticipant(forGood).isSpectateNextGame());
    }

    @Test
    @DisplayName("dying and reviving announce themselves once, and a spectator is never alive")
    void deathAndReviveFireOnce() {
        final PlayerMock player = register();
        final Participant participant = controller.getParticipant(player);
        final AtomicInteger deaths = count(ParticipantDeathEvent.class);
        final AtomicInteger revives = count(ParticipantReviveEvent.class);

        controller.setAlive(player, participant, false);
        controller.setAlive(player, participant, false);
        controller.setAlive(player, participant, true);
        controller.setSpectating(player, participant, true, false);

        assertEquals(1, deaths.get());
        assertEquals(1, revives.get());
        assertFalse(participant.isAlive());
    }

    @Test
    @DisplayName("starting and stopping spectating announce themselves, and so does staying out for the next game")
    void spectatingFires() {
        final PlayerMock player = register();
        final Participant participant = controller.getParticipant(player);
        final AtomicInteger starts = count(ParticipantStartSpectatingEvent.class);
        final AtomicInteger stops = count(ParticipantStopSpectatingEvent.class);

        controller.setSpectating(player, participant, true, false);
        controller.setSpectating(player, participant, true, false);
        controller.setSpectating(player, participant, true, true);
        controller.setSpectating(player, participant, false, false);

        assertEquals(2, starts.get());
        assertEquals(1, stops.get());
    }

    @Test
    @DisplayName("before a match everyone is in adventure and can't be hurt")
    void beforeAMatchNobodyIsHurt() {
        when(serverController.getCurrentState()).thenReturn(GameState.WAITING);
        final PlayerMock player = register();

        server.getScheduler().performOneTick();

        assertEquals(GameMode.ADVENTURE, player.getGameMode());
        assertTrue(player.isInvulnerable());
        assertFalse(player.getAllowFlight());
    }

    @Test
    @DisplayName("in a match the living play in adventure, and the dead and spectators watch in spectator")
    void inAMatchTheDeadWatch() {
        final PlayerMock living = register();
        final PlayerMock dead = register();
        final PlayerMock spectating = register();
        controller.setAlive(dead, controller.getParticipant(dead), false);
        controller.setSpectating(spectating, controller.getParticipant(spectating), true, false);

        server.getScheduler().performOneTick();

        assertEquals(GameMode.ADVENTURE, living.getGameMode());
        assertFalse(living.isInvulnerable());
        assertWatching(dead);
        assertWatching(spectating);
    }

    @Test
    @DisplayName("a revived player is put back in play a tick later")
    void revivedPlayersPlayAgain() {
        final PlayerMock player = register();
        final Participant participant = controller.getParticipant(player);
        controller.setAlive(player, participant, false);
        server.getScheduler().performOneTick();

        controller.setAlive(player, participant, true);
        server.getScheduler().performOneTick();

        assertEquals(GameMode.ADVENTURE, player.getGameMode());
        assertFalse(player.isInvulnerable());
    }

    private PlayerMock register() {
        final PlayerMock player = server.addPlayer();
        controller.registerPlayer(player, new Participant(player, mock(Client.class)));
        return player;
    }

    private static void assertWatching(PlayerMock player) {
        assertEquals(GameMode.SPECTATOR, player.getGameMode());
        assertTrue(player.isInvulnerable());
        assertTrue(player.isFlying());
    }

    private AtomicInteger count(Class<? extends Event> type) {
        final AtomicInteger count = new AtomicInteger();
        server.getPluginManager().registerEvent(type, mock(Listener.class), EventPriority.NORMAL, (listener, event) -> {
            if (type.isInstance(event)) {
                count.incrementAndGet();
            }
        }, MockBukkit.createMockPlugin());
        return count;
    }

}
