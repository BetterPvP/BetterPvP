package me.mykindos.betterpvp.game.framework.listener.team;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantDeathEvent;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * When the team balancer steps in during a match: as it starts, after a death on the fuller team, and when a player
 * leaves.
 */
class TeamBalancerRulesTest {

    private final Domination game = mock(Domination.class);
    private final PlayerController playerController = mock(PlayerController.class);
    private final DominationConfiguration configuration = mock(DominationConfiguration.class, RETURNS_DEEP_STUBS);
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private ServerMock server;
    private ServerController controller;
    private TeamBalancerHandler handler;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(game.getConfiguration()).thenReturn(configuration);
        when(game.getParticipants()).thenReturn(Set.of(red, blue));
        when(configuration.getForceBalanceAttribute().getValue()).thenReturn(true);
        when(configuration.getAutoBalanceOnDeathAttribute().getValue()).thenReturn(true);
        when(configuration.getDurationBeforeAutoBalanceAttribute().getValue()).thenReturn(Duration.ofSeconds(2));
        when(playerController.getThisGameSpectators()).thenReturn(Map.of());

        controller = TestServerControllers.create();
        handler = new TeamBalancerHandler(plugin, controller, playerController);
        controller.setGame(game);
        controller.transitionTo(GameState.STARTING);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theTeamsAreBalancedAsTheMatchStarts() {
        controller.transitionTo(GameState.IN_GAME);

        verify(game).balanceTeams(playerController);
    }

    @Test
    void theTeamsAreEmptiedWhenTheMatchIsOver() {
        controller.transitionTo(GameState.IN_GAME);
        controller.transitionTo(GameState.ENDING);
        controller.transitionTo(GameState.WAITING);

        verify(game).resetTeams();
    }

    @Test
    void aDeathOnTheFullerTeamMovesThePlayerToTheEmptierOne() {
        controller.transitionTo(GameState.IN_GAME);
        final Participant dead = join(red);
        join(red);
        join(blue);
        when(game.getPlayerTeam(dead.getPlayer())).thenReturn(red);

        handler.onParticipantDeath(new ParticipantDeathEvent(dead.getPlayer(), dead));
        server.getScheduler().performTicks(1);

        verify(game).removePlayerFromTeam(dead);
        verify(game).addPlayerToTeam(dead, blue);
    }

    @Test
    void aDeathOnTheEmptierTeamMovesNobody() {
        controller.transitionTo(GameState.IN_GAME);
        join(red);
        join(red);
        final Participant dead = join(blue);
        when(game.getPlayerTeam(dead.getPlayer())).thenReturn(blue);

        handler.onParticipantDeath(new ParticipantDeathEvent(dead.getPlayer(), dead));
        server.getScheduler().performTicks(1);

        verify(game, never()).addPlayerToTeam(any(), any());
    }

    @Test
    void aDeathMovesNobodyWithoutForcedBalance() {
        when(configuration.getForceBalanceAttribute().getValue()).thenReturn(false);
        controller.transitionTo(GameState.IN_GAME);
        final Participant dead = join(red);
        join(red);
        when(game.getPlayerTeam(dead.getPlayer())).thenReturn(red);

        handler.onParticipantDeath(new ParticipantDeathEvent(dead.getPlayer(), dead));
        server.getScheduler().performTicks(1);

        verify(game, never()).addPlayerToTeam(any(), any());
    }

    @Test
    void aLeaverWithLateJoinersWaitingIsReplacedAtOnce() {
        controller.transitionTo(GameState.IN_GAME);
        when(configuration.getAllowLateJoinsAttribute().getValue()).thenReturn(true);
        final Participant waiting = new Participant(server.addPlayer(), mock(Client.class));
        when(playerController.getThisGameSpectators()).thenReturn(Map.of(waiting.getPlayer(), waiting));

        handler.onPlayerQuit(quit(server.addPlayer()));

        verify(game, times(2)).balanceTeams(playerController);
    }

    @Test
    void aLeaverStartsTheTimerThatBalancesTheTeams() {
        controller.transitionTo(GameState.IN_GAME);

        handler.onPlayerQuit(quit(server.addPlayer()));
        server.getScheduler().performTicks(39);
        verify(game, times(1)).balanceTeams(playerController);

        server.getScheduler().performTicks(1);
        verify(game, times(2)).balanceTeams(playerController);
    }

    @Test
    void aLeaverFromBalancedTeamsChangesNothing() {
        controller.transitionTo(GameState.IN_GAME);
        when(game.isBalanced(playerController)).thenReturn(true);

        handler.onPlayerQuit(quit(server.addPlayer()));
        server.getScheduler().performTicks(60);

        verify(game, times(1)).balanceTeams(playerController);
    }

    private Participant join(Team team) {
        final PlayerMock player = server.addPlayer();
        final Participant participant = new Participant(player, mock(Client.class));
        team.getParticipants().add(participant);
        return participant;
    }

    private static PlayerQuitEvent quit(PlayerMock player) {
        return new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED);
    }
}
