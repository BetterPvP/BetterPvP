package me.mykindos.betterpvp.game.impl.domination.listener;

import me.mykindos.betterpvp.core.combat.death.events.CustomDeathEvent;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.controller.GameController;
import me.mykindos.betterpvp.game.impl.domination.model.CapturePoint;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.KillScoreAttribute;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.util.HashSet;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What happens in a running Domination game: a kill scores the killer's team the kill score, a living player who
 * walks onto a capture point joins it, and the capture points tick every server tick until the game leaves play.
 */
@DisplayName("A Domination game in play")
class DominationKillScoringTest {

    private final Domination game = mock(Domination.class);
    private final GameController gameController = mock(GameController.class);
    private final PlayerController playerController = mock(PlayerController.class);
    private final StatManager stats = mock(StatManager.class);
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private ServerMock server;
    private World world;
    private ServerController serverController;
    private DominationListener listener;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        serverController = TestServerControllers.create();
        serverController.setGame(game);
        serverController.transitionTo(GameState.STARTING);
        serverController.transitionTo(GameState.IN_GAME);
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        final Constructor<KillScoreAttribute> constructor = KillScoreAttribute.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        final KillScoreAttribute killScore = constructor.newInstance();
        killScore.setValue(25);
        listener = new DominationListener(game, gameController, serverController, playerController, plugin, killScore,
                stats);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a kill scores the killer's team the kill score")
    void aKillScoresTheKillersTeam() {
        final PlayerMock killer = server.addPlayer();
        when(game.getPlayerTeam(killer)).thenReturn(red);

        listener.onPlayerDeath(death(server.addPlayer(), killer));

        verify(gameController).addPoints(red, 25);
    }

    @Test
    @Disabled("CLANS-230: the kill points stat is recorded against the player killed")
    @DisplayName("credits the kill points stat to the killer")
    void creditsTheKillPointsStatToTheKiller() {
        final PlayerMock killer = server.addPlayer();
        when(game.getPlayerTeam(killer)).thenReturn(red);

        listener.onPlayerDeath(death(server.addPlayer(), killer));

        verify(stats).incrementGameMapStat(eq(killer.getUniqueId()), any(), eq(25L));
    }

    @Test
    @DisplayName("a death without a player killer scores nothing")
    void noPlayerKillerNoPoints() {
        listener.onPlayerDeath(death(server.addPlayer(), mock(Zombie.class)));

        verify(gameController, never()).addPoints(any(), anyInt());
        verify(stats, never()).incrementGameMapStat(any(), any(), anyLong());
    }

    @Test
    @DisplayName("a living player who walks onto a capture point joins it, and only that one")
    void walkingOntoAPointJoinsIt() {
        final PlayerMock player = alive(server.addPlayer(), true);
        when(game.getPlayerTeam(player)).thenReturn(red);
        final CapturePoint far = point(false);
        final CapturePoint near = point(true);
        when(gameController.getCapturePoints()).thenReturn(List.of(far, near));

        listener.onPlayerMove(move(player));

        verify(near).addPlayer(player, red);
        verify(far, never()).addPlayer(any(), any());
    }

    @Test
    @DisplayName("a dead player, or one between games, takes no point")
    void deadOrIdlePlayersTakeNothing() {
        final CapturePoint near = point(true);
        when(gameController.getCapturePoints()).thenReturn(List.of(near));
        final PlayerMock dead = alive(server.addPlayer(), false);
        when(game.getPlayerTeam(dead)).thenReturn(red);

        listener.onPlayerMove(move(dead));
        serverController.transitionTo(GameState.ENDING);
        final PlayerMock late = alive(server.addPlayer(), true);
        when(game.getPlayerTeam(late)).thenReturn(red);
        listener.onPlayerMove(move(late));

        verify(near, never()).addPlayer(any(), any());
    }

    @Test
    @DisplayName("the capture points tick every server tick until the game leaves play")
    void ticksUntilTheGameLeavesPlay() {
        server.getScheduler().performTicks(5);
        verify(gameController, times(5)).tick();

        serverController.transitionTo(GameState.ENDING);
        server.getScheduler().performTicks(5);

        verify(gameController, times(5)).tick();
    }

    private CustomDeathEvent death(PlayerMock killed, LivingEntity killer) {
        final CustomDeathEvent event = mock(CustomDeathEvent.class);
        when(event.getKilled()).thenReturn(killed);
        when(event.getKiller()).thenReturn(killer);
        return event;
    }

    private PlayerMock alive(PlayerMock player, boolean alive) {
        final Participant participant = mock(Participant.class);
        when(participant.isAlive()).thenReturn(alive);
        when(playerController.getParticipant(player)).thenReturn(participant);
        return player;
    }

    private CapturePoint point(boolean inRange) {
        final CapturePoint point = mock(CapturePoint.class);
        when(point.isInRange(any(Location.class))).thenReturn(inRange);
        return point;
    }

    private PlayerMoveEvent move(PlayerMock player) {
        final Location from = new Location(world, 0, 64, 0);
        final Location to = new Location(world, 3, 64, 0);
        player.teleport(to);
        return new PlayerMoveEvent(player, from, to);
    }

}
