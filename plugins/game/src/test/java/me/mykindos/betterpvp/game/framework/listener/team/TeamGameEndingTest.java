package me.mykindos.betterpvp.game.framework.listener.team;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantStartSpectatingEvent;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.DominationMatch;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class TeamGameEndingTest {

    private final PlayerController playerController = mock(PlayerController.class);
    private final DominationConfiguration configuration = mock(DominationConfiguration.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private Domination game;
    private Team red;
    private Team blue;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // Real teams, while the attributes a match would inject and the tab list are stubbed
        game = spy(new Domination(mock(DominationMatch.Factory.class), () -> mock(PlayerListManager.class), mock(ClientManager.class)));
        doReturn(configuration).when(game).getConfiguration();
        when(configuration.getRespawnsAttribute().getValue()).thenReturn(true);
        doAnswer(invocation -> {
            game.getTeams().values().forEach(team -> team.getParticipants().remove(invocation.<Participant>getArgument(0)));
            return null;
        }).when(game).removePlayerFromTeam(any());
        final Iterator<Team> teams = game.getTeams().values().iterator();
        red = teams.next();
        blue = teams.next();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aGameEveryoneLeavesEnds() {
        final PlayerMock redPlayer = join(red, true);
        final PlayerMock bluePlayer = join(blue, true);
        final ServerController controller = TestServerControllers.create();
        final TeamJoinQuitListener listener = new TeamJoinQuitListener(controller, playerController);
        controller.setGame(game);
        controller.transitionTo(GameState.STARTING);
        controller.transitionTo(GameState.IN_GAME);

        listener.onStartSpectate(new ParticipantStartSpectatingEvent(redPlayer, playerController.getParticipant(redPlayer)));
        listener.onStartSpectate(new ParticipantStartSpectatingEvent(bluePlayer, playerController.getParticipant(bluePlayer)));

        assertEquals(GameState.ENDING, controller.getCurrentState());
    }

    @Test
    void aTeamWhosePlayersAreAllDeadIsOutWithoutRespawns() {
        when(configuration.getRespawnsAttribute().getValue()).thenReturn(false);
        join(red, true);
        join(blue, false);

        assertTrue(game.attemptGracefulEnding());
        assertEquals(List.of(red), game.getWinners());
    }

    private PlayerMock join(Team team, boolean alive) {
        final PlayerMock player = server.addPlayer();
        final Participant participant = mock(Participant.class);
        when(participant.getPlayer()).thenReturn(player);
        when(participant.isAlive()).thenReturn(alive);
        when(playerController.getParticipant(player)).thenReturn(participant);
        team.getParticipants().add(participant);
        return player;
    }
}
