package me.mykindos.betterpvp.game.framework.model.team;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.game.framework.TeamGame;
import me.mykindos.betterpvp.game.framework.configuration.TeamGameConfiguration;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * How the generic balancer spreads players over teams and decides whether teams are balanced. The game is a mock that
 * keeps real {@link Team}s, since a real team game reaches the plugin for tab colours and chat channels.
 */
class GenericTeamBalancerProviderTest {

    private final GenericTeamBalancerProvider balancer = new GenericTeamBalancerProvider();
    private final PlayerController playerController = mock(PlayerController.class);
    private final Map<Player, Participant> participants = new LinkedHashMap<>();
    private final Map<Player, Participant> spectators = new LinkedHashMap<>();
    private final TeamGameConfiguration configuration = mock(TeamGameConfiguration.class, RETURNS_DEEP_STUBS);
    private final Map<TeamProperties, Team> teams = new LinkedHashMap<>();
    private ServerMock server;
    private TeamGame<?> game;
    private Team red;
    private Team blue;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        red = team(TeamProperties.defaultRed(8));
        blue = team(TeamProperties.defaultBlue(8));
        game = game();
        when(playerController.getParticipants()).thenReturn(participants);
        when(playerController.getThisGameSpectators()).thenReturn(spectators);
        when(configuration.getRespawnsAttribute().getValue()).thenReturn(true);
        when(configuration.getMaxImbalanceAttribute().getValue()).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void playersWithoutATeamAreSpreadEvenly() {
        for (int i = 0; i < 5; i++) {
            participant();
        }

        balancer.balanceTeams(game, playerController);

        assertEquals(Set.of(2, 3), Set.of(red.getParticipants().size(), blue.getParticipants().size()));
    }

    @Test
    void aSpectatorJoinsATeamWhenLateJoinsAreAllowed() {
        when(configuration.getAllowLateJoinsAttribute().getValue()).thenReturn(true);
        final Participant onRed = participant();
        red.getParticipants().add(onRed);
        final Participant waiting = spectator();

        balancer.balanceTeams(game, playerController);

        assertTrue(blue.getParticipants().contains(waiting));
        verify(playerController).setSpectating(waiting.getPlayer(), waiting, false, false);
    }

    @Test
    void aSpectatorStaysOutWhenLateJoinsAreNotAllowed() {
        participant();
        final Participant waiting = spectator();

        balancer.balanceTeams(game, playerController);

        assertNull(game.getPlayerTeam(waiting.getPlayer()));
    }

    @Test
    void aStackedTeamStaysStackedWithoutForcedBalance() {
        final List<Participant> onRed = onTeam(red, 4);

        balancer.balanceTeams(game, playerController);

        assertEquals(new HashSet<>(onRed), red.getParticipants());
        assertTrue(blue.getParticipants().isEmpty());
    }

    @Test
    void forcedBalanceMovesTheExcessToTheSmallerTeam() {
        when(configuration.getForceBalanceAttribute().getValue()).thenReturn(true);
        onTeam(red, 4);

        balancer.balanceTeams(game, playerController);

        assertEquals(2, red.getParticipants().size());
        assertEquals(2, blue.getParticipants().size());
    }

    @Test
    void aPlayerNoTeamHasRoomForSpectates() {
        teams.clear();
        red = team(TeamProperties.defaultRed(1));
        blue = team(TeamProperties.defaultBlue(1));
        final List<Participant> players = List.of(participant(), participant(), participant());

        balancer.balanceTeams(game, playerController);

        final List<Participant> left = players.stream().filter(p -> game.getPlayerTeam(p.getPlayer()) == null).toList();
        assertEquals(1, left.size());
        verify(playerController).setSpectating(left.getFirst().getPlayer(), left.getFirst(), true, false);
    }

    @Test
    void aGameWithoutRespawnsIsAlwaysBalanced() {
        when(configuration.getRespawnsAttribute().getValue()).thenReturn(false);
        onTeam(red, 5);

        assertTrue(balancer.isBalanced(game, playerController));
    }

    @Test
    void teamsWithinTheMaxImbalanceAreBalanced() {
        onTeam(red, 3);
        onTeam(blue, 2);

        assertTrue(balancer.isBalanced(game, playerController));
    }

    @Test
    void teamsBeyondTheMaxImbalanceAreNot() {
        onTeam(red, 3);
        onTeam(blue, 1);

        assertFalse(balancer.isBalanced(game, playerController));
    }

    @Test
    void aWaitingLateJoinerUnbalancesTheGame() {
        when(configuration.getAllowLateJoinsAttribute().getValue()).thenReturn(true);
        onTeam(red, 1);
        onTeam(blue, 1);
        spectator();

        assertFalse(balancer.isBalanced(game, playerController));
    }

    private Team team(TeamProperties properties) {
        final Team team = new Team(properties, new HashSet<>());
        teams.put(properties, team);
        return team;
    }

    private Participant participant() {
        final Participant participant = new Participant(server.addPlayer(), mock(Client.class));
        participants.put(participant.getPlayer(), participant);
        return participant;
    }

    private Participant spectator() {
        final Participant participant = new Participant(server.addPlayer(), mock(Client.class));
        spectators.put(participant.getPlayer(), participant);
        return participant;
    }

    private List<Participant> onTeam(Team team, int count) {
        final List<Participant> added = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final Participant participant = participant();
            team.getParticipants().add(participant);
            added.add(participant);
        }
        return added;
    }

    // A team game that keeps its teams the way TeamGame does, without the tab colours and chat channels
    @SuppressWarnings("unchecked")
    private TeamGame<?> game() {
        final TeamGame<TeamGameConfiguration> mocked = mock(TeamGame.class);
        when(mocked.getConfiguration()).thenReturn(configuration);
        when(mocked.getTeams()).thenAnswer(invocation -> teams);
        when(mocked.getParticipants()).thenAnswer(invocation -> new HashSet<>(teams.values()));
        when(mocked.getPlayerTeam(any(Player.class))).thenAnswer(invocation -> teamOf(invocation.getArgument(0)));
        when(mocked.removePlayerFromTeam(any())).thenAnswer(invocation -> {
            final Participant participant = invocation.getArgument(0);
            final Team team = teamOf(participant.getPlayer());
            if (team != null) {
                team.getParticipants().remove(participant);
            }
            return team;
        });
        when(mocked.addPlayerToTeam(any(), any())).thenAnswer(invocation -> {
            final Participant participant = invocation.getArgument(0);
            final Team team = invocation.getArgument(1);
            if (team.getParticipants().size() >= team.getProperties().size()) {
                return false;
            }
            team.getParticipants().add(participant);
            return true;
        });
        return mocked;
    }

    private Team teamOf(Player player) {
        final Map<Player, Team> byPlayer = new HashMap<>();
        teams.values().forEach(team -> team.getParticipants().forEach(p -> byPlayer.put(p.getPlayer(), team)));
        return byPlayer.get(player);
    }
}
