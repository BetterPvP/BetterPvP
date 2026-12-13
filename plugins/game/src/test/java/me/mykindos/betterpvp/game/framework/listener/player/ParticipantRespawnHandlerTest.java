package me.mykindos.betterpvp.game.framework.listener.player;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantDeathEvent;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ParticipantRespawnHandlerTest {

    private final PlayerController playerController = mock(PlayerController.class);
    private ServerMock server;
    private ServerController controller;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        final DominationConfiguration configuration = mock(DominationConfiguration.class, RETURNS_DEEP_STUBS);
        when(configuration.getRespawnsAttribute().getValue()).thenReturn(true);
        when(configuration.getRespawnTimerAttribute().getValue()).thenReturn(1.0);
        final Domination game = mock(Domination.class);
        when(game.getConfiguration()).thenReturn(configuration);

        controller = TestServerControllers.create();
        final ParticipantRespawnHandler handler = new ParticipantRespawnHandler(plugin,
                mock(ClientManager.class, RETURNS_DEEP_STUBS), playerController, controller);
        controller.setGame(game);
        controller.transitionTo(GameState.STARTING);
        controller.transitionTo(GameState.IN_GAME);

        final PlayerMock player = server.addPlayer();
        final Participant participant = new Participant(player, mock(Client.class));
        when(playerController.getParticipant(player)).thenReturn(participant);
        handler.onDeath(new ParticipantDeathEvent(player, participant));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aDeadParticipantStaysDeadOnceTheGameIsWon() {
        controller.transitionTo(GameState.ENDING);
        // Past the one-second respawn timer
        server.getScheduler().performTicks(40);

        verify(playerController, never()).setAlive(any(), any(), eq(true));
    }
}
