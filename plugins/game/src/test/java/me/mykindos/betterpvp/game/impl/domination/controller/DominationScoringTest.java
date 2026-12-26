package me.mykindos.betterpvp.game.impl.domination.controller;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.DominationMatch;
import me.mykindos.betterpvp.game.impl.domination.model.CapturePoint;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.ScoreToWinAttribute;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedConstruction;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * How Domination is won: points add up per team to the score to win, the team ahead is the winner if time runs out,
 * and the first team to the score ends the game.
 */
@DisplayName("Domination scoring")
class DominationScoringTest {

    private final ServerController serverController = mock(ServerController.class);
    private final MapManager mapManager = mock(MapManager.class, RETURNS_DEEP_STUBS);
    private final DominationConfiguration configuration = mock(DominationConfiguration.class);
    private Domination game;
    private GameController controller;
    private Team red;
    private Team blue;

    @BeforeEach
    void setUp() throws Exception {
        MockBukkit.mock();
        game = spy(new Domination(mock(DominationMatch.Factory.class), () -> mock(PlayerListManager.class), mock(ClientManager.class)));
        doReturn(configuration).when(game).getConfiguration();
        final Constructor<ScoreToWinAttribute> constructor = ScoreToWinAttribute.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        final ScoreToWinAttribute scoreToWin = constructor.newInstance();
        scoreToWin.setValue(100);
        when(configuration.getScoreToWinAttribute()).thenReturn(scoreToWin);
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        red = game.getTeam("Red");
        blue = game.getTeam("Blue");

        controller = new GameController(serverController, game, mapManager, configuration, mock(ClientManager.class),
                mock(StatManager.class));
        when(mapManager.getCurrentMap().regexRegion(anyString(), eq(CuboidRegion.class))).thenAnswer(call -> Stream.empty());
        controller.setup();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("every team starts on nothing")
    void teamsStartOnNothing() {
        assertEquals(0, controller.getScores().get(red));
        assertEquals(0, controller.getScores().get(blue));
    }

    @Test
    @DisplayName("points add up, and the team ahead is the winner so far without ending the game")
    void pointsAddUpAndTheLeaderIsTheWinnerSoFar() {
        controller.addPoints(red, 30);
        controller.addPoints(blue, 25);
        controller.addPoints(blue, 25);

        assertEquals(30, controller.getScores().get(red));
        assertEquals(50, controller.getScores().get(blue));
        assertEquals(List.of(blue), game.getWinners());
        verify(serverController, never()).transitionTo(any());
    }

    @Test
    @DisplayName("the points that reach the score to win end the game, and the score stops at it")
    void reachingTheScoreEndsTheGame() {
        controller.addPoints(red, 90);
        controller.addPoints(red, 25);

        assertEquals(100, controller.getScores().get(red));
        assertEquals(List.of(red), game.getWinners());
        verify(serverController).transitionTo(GameState.ENDING);
    }

    @Test
    @DisplayName("no points are scored once the game is ending")
    void noPointsWhileEnding() {
        when(serverController.getCurrentState()).thenReturn(GameState.ENDING);

        controller.addPoints(red, 40);

        assertEquals(0, controller.getScores().get(red));
    }

    @Test
    @DisplayName("a tick ticks every capture point and ends a game a team has won")
    void aTickEndsAWonGame() {
        final CapturePoint point = mock(CapturePoint.class);
        controller.getCapturePoints().add(point);
        controller.getScores().put(blue, 100);

        controller.tick();

        verify(point).tick();
        assertEquals(List.of(blue), game.getWinners());
        verify(serverController).transitionTo(GameState.ENDING);
    }

    @Test
    @DisplayName("setup makes a capture point for each capture_point_ region, named after its last part")
    void setupMakesACapturePointPerRegion() {
        final CuboidRegion mid = mock(CuboidRegion.class);
        when(mid.getName()).thenReturn("capture_point_mid");
        final CuboidRegion north = mock(CuboidRegion.class);
        when(north.getName()).thenReturn("capture_point_north");
        when(mapManager.getCurrentMap().regexRegion(eq("capture_point_.+"), eq(CuboidRegion.class)))
                .thenAnswer(call -> Stream.of(mid, north));

        try (MockedConstruction<CapturePoint> points = mockConstruction(CapturePoint.class,
                (point, context) -> when(point.getName()).thenReturn((String) context.arguments().getFirst()))) {
            final GameController fresh = new GameController(serverController, game, mapManager, configuration,
                    mock(ClientManager.class), mock(StatManager.class));
            fresh.setup();

            assertEquals(List.of("mid", "north"), fresh.getCapturePoints().stream().map(CapturePoint::getName).toList());
            points.constructed().forEach(point -> verify(point).setup());

            fresh.tearDown();
            points.constructed().forEach(point -> verify(point).tearDown());
        }
    }

}
