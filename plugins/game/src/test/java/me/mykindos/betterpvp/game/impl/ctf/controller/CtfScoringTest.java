package me.mykindos.betterpvp.game.impl.ctf.controller;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.AllowLateJoinsAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.RespawnsAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.AutoBalanceOnDeathAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.team.ForceBalanceAttribute;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.ctf.CtfMatch;
import me.mykindos.betterpvp.game.impl.ctf.model.CTFConfiguration;
import me.mykindos.betterpvp.game.impl.ctf.model.Flag;
import me.mykindos.betterpvp.game.impl.ctf.model.attribute.ScoreToWinAttribute;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.MockedConstruction;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
 * How Capture the Flag is won: the first team to the score to win, or the team ahead when time runs out, and on a tie
 * a sudden death that the next capture decides.
 */
@DisplayName("Capture the Flag scoring")
class CtfScoringTest {

    private final ServerController serverController = mock(ServerController.class);
    private final MapManager mapManager = mock(MapManager.class, RETURNS_DEEP_STUBS);
    private final CTFConfiguration configuration = mock(CTFConfiguration.class);
    private ServerMock server;
    private CaptureTheFlag game;
    private GameController controller;
    private Team red;
    private Team blue;
    private RespawnsAttribute respawns;
    private AllowLateJoinsAttribute lateJoins;
    private ForceBalanceAttribute forceBalance;
    private AutoBalanceOnDeathAttribute balanceOnDeath;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        // Real teams from the game's own setup, with the attributes a match would inject made here
        game = spy(new CaptureTheFlag(mock(CtfMatch.Factory.class), () -> mock(PlayerListManager.class), mock(ClientManager.class)));
        doReturn(configuration).when(game).getConfiguration();
        final ScoreToWinAttribute scoreToWin = create(ScoreToWinAttribute.class);
        scoreToWin.setValue(3);
        when(configuration.getScoreToWinAttribute()).thenReturn(scoreToWin);
        respawns = create(RespawnsAttribute.class);
        lateJoins = create(AllowLateJoinsAttribute.class);
        forceBalance = create(ForceBalanceAttribute.class);
        balanceOnDeath = create(AutoBalanceOnDeathAttribute.class);
        when(configuration.getRespawnsAttribute()).thenReturn(respawns);
        when(configuration.getAllowLateJoinsAttribute()).thenReturn(lateJoins);
        when(configuration.getForceBalanceAttribute()).thenReturn(forceBalance);
        when(configuration.getAutoBalanceOnDeathAttribute()).thenReturn(balanceOnDeath);

        red = game.getTeam("Red");
        blue = game.getTeam("Blue");
        controller = new GameController(serverController, game, mapManager, mock(FlagInventoryCache.class),
                mock(ClientManager.class), mock(PacketHatController.class), mock(EffectManager.class),
                mock(StatManager.class));
        controller.getCaptures().put(red, 0);
        controller.getCaptures().put(blue, 0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a capture short of the score to win makes the team ahead the winner if time runs out")
    void aCaptureMakesTheLeaderTheWinnerSoFar() {
        controller.scoreCapture(red, flag(blue));
        assertEquals(List.of(red), game.getWinners());

        controller.scoreCapture(blue, flag(red));
        controller.scoreCapture(blue, flag(red));

        assertEquals(2, controller.getCaptures().get(blue));
        assertEquals(List.of(blue), game.getWinners());
        verify(serverController, never()).transitionTo(any());
    }

    @Test
    @DisplayName("the capture that reaches the score to win ends the game")
    void reachingTheScoreEndsTheGame() {
        controller.scoreCapture(red, flag(blue));
        controller.scoreCapture(red, flag(blue));
        controller.scoreCapture(red, flag(blue));

        assertEquals(List.of(red), game.getWinners());
        verify(serverController).transitionTo(GameState.ENDING);
    }

    @Test
    @DisplayName("time running out with one team ahead ends the game in its favour")
    void timeRunningOutWithALeaderEndsIt() {
        controller.scoreCapture(red, flag(blue));

        assertFalse(controller.triggerSuddenDeath());

        assertFalse(controller.isSuddenDeath());
        assertEquals(List.of(red), game.getWinners());
        verify(serverController).transitionTo(GameState.ENDING);
    }

    @Test
    @DisplayName("time running out on a tie starts sudden death: no respawns, late joins or balancing")
    void aTieStartsSuddenDeath() {
        controller.scoreCapture(red, flag(blue));
        controller.scoreCapture(blue, flag(red));

        assertTrue(controller.triggerSuddenDeath());

        assertTrue(controller.isSuddenDeath());
        assertFalse(respawns.getValue());
        assertFalse(lateJoins.getValue());
        assertFalse(forceBalance.getValue());
        assertFalse(balanceOnDeath.getValue());
        verify(serverController, never()).transitionTo(any());
    }

    @Test
    @DisplayName("in sudden death the next capture wins, whatever the score")
    void inSuddenDeathTheNextCaptureWins() {
        controller.triggerSuddenDeath();

        controller.scoreCapture(blue, flag(red));

        assertEquals(List.of(blue), game.getWinners());
        verify(serverController).transitionTo(GameState.ENDING);
    }

    @Test
    @DisplayName("setup puts a flag at each team's flag region and starts every team on nothing")
    void setupPlacesAFlagPerTeam() {
        final MappedWorld map = mapManager.getCurrentMap();
        final Location redBase = new Location(server.addSimpleWorld("arena"), 1, 64, 1);
        final Location blueBase = new Location(redBase.getWorld(), 90, 64, 90);
        when(map.findRegion(eq("flag_red"), eq(PerspectiveRegion.class))).thenAnswer(call -> Stream.of(region(redBase)));
        when(map.findRegion(eq("flag_blue"), eq(PerspectiveRegion.class))).thenAnswer(call -> Stream.of(region(blueBase)));
        controller.getCaptures().clear();

        try (MockedConstruction<Flag> flags = mockConstruction(Flag.class)) {
            controller.setup();

            assertEquals(2, flags.constructed().size());
            flags.constructed().forEach(flag -> {
                verify(flag).setup();
                verify(flag).spawn();
            });
            assertEquals(2, controller.getFlags().size());
            assertEquals(0, controller.getCaptures().get(red));
            assertEquals(0, controller.getCaptures().get(blue));

            controller.tearDown();
            flags.constructed().forEach(flag -> verify(flag).tearDown());
        }
    }

    @Test
    @DisplayName("setup on a map missing a team's flag region places no flag for it")
    void setupWithoutARegionPlacesNoFlag() {
        when(mapManager.getCurrentMap().findRegion(any(), eq(PerspectiveRegion.class))).thenAnswer(call -> Stream.empty());

        try (MockedConstruction<Flag> flags = mockConstruction(Flag.class)) {
            controller.setup();

            assertTrue(flags.constructed().isEmpty());
            assertTrue(controller.getFlags().isEmpty());
        }
    }

    private Flag flag(Team owner) {
        final Flag flag = mock(Flag.class);
        when(flag.getTeam()).thenReturn(owner);
        return flag;
    }

    private static PerspectiveRegion region(Location location) {
        final PerspectiveRegion region = mock(PerspectiveRegion.class);
        when(region.getLocation()).thenReturn(location);
        return region;
    }

    private static <T> T create(Class<T> type) throws Exception {
        final Constructor<T> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }
}
