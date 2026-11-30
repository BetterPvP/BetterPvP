package me.mykindos.betterpvp.game.framework.listener.team;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantStartSpectatingEvent;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeamBalancerHandlerTest {

    private final Domination game = mock(Domination.class);
    private ServerMock server;
    private ServerController controller;
    private TeamBalancerHandler handler;
    private PlayerMock player;
    private Participant participant;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        final DominationConfiguration configuration = mock(DominationConfiguration.class, RETURNS_DEEP_STUBS);
        when(configuration.getAllowLateJoinsAttribute().getValue()).thenReturn(true);
        when(configuration.getRespawnTimerAttribute().getValue()).thenReturn(1.0);
        when(game.getConfiguration()).thenReturn(configuration);
        when(game.getParticipants()).thenReturn(Set.of(mock(Team.class, RETURNS_DEEP_STUBS)));

        controller = TestServerControllers.create();
        handler = new TeamBalancerHandler(plugin, controller, mock(PlayerController.class));
        controller.setGame(game);
        controller.transitionTo(GameState.STARTING);
        controller.transitionTo(GameState.IN_GAME);

        player = server.addPlayer();
        participant = new Participant(player, mock(Client.class));
        handler.onStartSpectate(new ParticipantStartSpectatingEvent(player, participant));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aLateJoinLandsOnATeamWhileTheGameRuns() {
        server.getScheduler().performTicks(40);

        verify(game).addPlayerToTeam(any(), any());
    }

    @Test
    void aLateJoinIsDroppedOnceTheGameEnds() {
        controller.transitionTo(GameState.ENDING);
        controller.transitionTo(GameState.WAITING);
        server.getScheduler().performTicks(40);

        verify(game, never()).addPlayerToTeam(any(), any());
    }

    @Test
    void aLateJoinerWhoLeftIsNeverPutOnATeam() {
        player.disconnect();
        server.getScheduler().performTicks(40);

        verify(game, never()).addPlayerToTeam(any(), any());
    }
}
