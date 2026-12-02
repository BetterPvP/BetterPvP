package me.mykindos.betterpvp.game.framework.listener.state;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapNativeStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapStat;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantStartSpectatingEvent;
import me.mykindos.betterpvp.game.framework.model.stats.GameInfo;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What a match records about each player: their team, wins and losses, and time spent playing or watching.
 */
class GameStatListenerTest {

    private final Domination game = mock(Domination.class);
    private final PlayerController playerController = mock(PlayerController.class);
    private final StatManager stats = mock(StatManager.class);
    private final MapManager maps = mock(MapManager.class, RETURNS_DEEP_STUBS);
    private final Map<Player, Participant> participants = new LinkedHashMap<>();
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private ServerMock server;
    private ServerController controller;
    private GameStatListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(maps.getWaitingLobby().getMetadata().getName()).thenReturn("Lobby Island");
        when(maps.getCurrentMap().getName()).thenReturn("Sunken Ruins");
        final DominationConfiguration configuration = mock(DominationConfiguration.class, RETURNS_DEEP_STUBS);
        when(configuration.getName()).thenReturn("Domination");
        when(game.getConfiguration()).thenReturn(configuration);
        final AtomicReference<GameInfo> info = new AtomicReference<>();
        doAnswer(call -> {
            info.set(call.getArgument(0));
            return null;
        }).when(game).setGameInfo(any());
        when(game.getGameInfo()).thenAnswer(call -> info.get());
        final Map<String, Team> byName = new HashMap<>(Map.of("Red", red, "Blue", blue));
        when(game.getTeam(any(String.class))).thenAnswer(call -> byName.get(call.<String>getArgument(0)));
        when(game.getPlayerTeam(any(UUID.class))).thenAnswer(call -> teamOf(call.getArgument(0)));
        when(playerController.getParticipants()).thenReturn(participants);
        when(playerController.getParticipant(any())).thenAnswer(call -> participants.get(call.<Player>getArgument(0)));

        controller = TestServerControllers.create();
        listener = new GameStatListener(controller, playerController, mock(ClientManager.class), stats, maps, plugin);
        controller.setGame(game);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theStartRecordsEachPlayersTeam() {
        final PlayerMock onRed = join(red);
        final PlayerMock waiting = join(null);

        start();

        final GameInfo info = controller.getCurrentGameInfo();
        assertEquals("Red", info.getPlayerTeams().get(onRed.getUniqueId()));
        assertEquals(GameTeamMapStat.SPECTATOR_TEAM_NAME, info.getPlayerTeams().get(waiting.getUniqueId()));
        verify(stats, atLeastOnce()).save(info);
    }

    @Test
    void theWinningTeamGetsAWinAndTheLosingTeamALoss() {
        final PlayerMock winner = join(red);
        final PlayerMock loser = join(blue);
        start();
        when(game.getWinners()).thenReturn(List.of(red));

        controller.transitionTo(GameState.ENDING);

        assertEquals(List.of(GameTeamMapNativeStat.Action.WIN), results(winner));
        assertEquals(List.of(GameTeamMapNativeStat.Action.LOSS), results(loser));
    }

    @Test
    @Disabled("CLANS-246: a spectator on record makes List.of winners throw, and the match's results are lost")
    void aSpectatorAtTheEndGetsNoResultAndStopsNobodyElses() {
        final PlayerMock winner = join(red);
        final PlayerMock watcher = join(null);
        start();
        // Domination and CTF declare their winner with List.of, which refuses to look for a missing team
        when(game.getWinners()).thenReturn(List.of(red));

        controller.transitionTo(GameState.ENDING);

        assertEquals(List.of(GameTeamMapNativeStat.Action.WIN), results(winner));
        assertEquals(List.of(), results(watcher));
    }

    @Test
    void aDrawGivesEveryTeamALoss() {
        final PlayerMock first = join(red);
        final PlayerMock second = join(blue);
        start();
        when(game.getWinners()).thenReturn(List.of());

        controller.transitionTo(GameState.ENDING);

        assertEquals(List.of(GameTeamMapNativeStat.Action.LOSS), results(first));
        assertEquals(List.of(GameTeamMapNativeStat.Action.LOSS), results(second));
    }

    @Test
    void afterTheMatchStatsGoToAFreshLobbyRecord() {
        join(red);
        start();
        final GameInfo match = controller.getCurrentGameInfo();
        when(game.getWinners()).thenReturn(List.of(red));

        controller.transitionTo(GameState.ENDING);

        final GameInfo lobby = controller.getCurrentGameInfo();
        assertNotEquals(match.getId(), lobby.getId());
        verify(stats, times(2)).save(match);
    }

    @Test
    void someoneJoiningTheLobbyHasNoTeam() {
        final UUID id = UUID.randomUUID();

        listener.assignGameTeam(id);

        assertEquals(GameTeamMapStat.NONE_TEAM_NAME, controller.getCurrentGameInfo().getPlayerTeams().get(id));
    }

    @Test
    void timeBeforeSpectatingCountsAsPlayed() {
        final PlayerMock player = join(red);
        final Participant participant = participants.get(player);

        listener.onStartSpectate(new ParticipantStartSpectatingEvent(player, participant));

        assertEquals(List.of(GameTeamMapNativeStat.Action.GAME_TIME_PLAYED), timeActions(participant));
    }

    @Test
    void timeWhileSpectatingCountsAsWatched() {
        final PlayerMock player = join(red);
        final Participant participant = spy(participants.get(player));
        when(participant.isSpectating()).thenReturn(true);
        participants.put(player, participant);

        listener.onUpdate(participant.getClient(), 1000L);

        assertEquals(List.of(GameTeamMapNativeStat.Action.SPECTATE_TIME), timeActions(participant));
    }

    @Test
    @Disabled("CLANS-247: GameInfo takes the map name first, so every match is stored with game and map swapped")
    void aMatchIsRecordedUnderItsGameAndMap() {
        start();

        final GameInfo info = controller.getCurrentGameInfo();
        assertEquals("Domination", info.getGameName());
        assertEquals("Sunken Ruins", info.getMapName());
    }

    private void start() {
        controller.transitionTo(GameState.STARTING);
        controller.transitionTo(GameState.IN_GAME);
        server.getScheduler().performTicks(1);
    }

    private PlayerMock join(Team team) {
        final PlayerMock player = server.addPlayer();
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.getUniqueId()).thenReturn(player.getUniqueId());
        when(client.getGamer().getPlayer()).thenReturn(player);
        final Participant participant = new Participant(player, client);
        participants.put(player, participant);
        if (team != null) {
            team.getParticipants().add(participant);
        }
        return player;
    }

    private Team teamOf(UUID id) {
        for (Team team : List.of(red, blue)) {
            if (team.getParticipants().stream().anyMatch(p -> p.getPlayer().getUniqueId().equals(id))) {
                return team;
            }
        }
        return null;
    }

    private List<GameTeamMapNativeStat.Action> results(Player player) {
        return actions(player.getUniqueId()).stream()
                .filter(action -> action == GameTeamMapNativeStat.Action.WIN
                        || action == GameTeamMapNativeStat.Action.LOSS)
                .toList();
    }

    private List<GameTeamMapNativeStat.Action> timeActions(Participant participant) {
        return actions(participant.getClient().getUniqueId());
    }

    private List<GameTeamMapNativeStat.Action> actions(UUID id) {
        return mockingDetails(stats).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("incrementGameMapStat"))
                .filter(call -> id.equals(call.getArgument(0)))
                .map(call -> ((GameTeamMapNativeStat) call.<GameTeamMapStat.GameTeamMapStatBuilder<?, ?>>getArgument(1)
                        .build()).getAction())
                .toList();
    }
}
