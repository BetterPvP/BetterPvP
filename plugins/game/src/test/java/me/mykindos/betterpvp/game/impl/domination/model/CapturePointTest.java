package me.mykindos.betterpvp.game.impl.domination.model;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.controller.GameController;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.CapturePointScoreAttribute;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.SecondsToCaptureAttribute;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.MockedConstruction;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A Domination capture point: one team alone takes it at a rate that grows with its players, two teams freeze it, an
 * opposing team wears an owned point down, and an empty point drifts back to whoever held it.
 */
@DisplayName("A capture point")
class CapturePointTest {

    /** One player alone takes a neutral point in one second, 20 ticks. */
    private static final float SECONDS_TO_CAPTURE = 1f;

    private ServerMock server;
    private World world;
    private MockedConstruction<CapturePointBlocks> blocks;
    private MockedConstruction<CapturePointFX> fx;
    private final GameController controller = mock(GameController.class);
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private CapturePoint point;
    /** The point only holds its players weakly, as the server holds them, so the test keeps them alive. */
    private final List<Player> players = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        // The point's blocks and particles need a built map, which these rules do not
        blocks = mockConstruction(CapturePointBlocks.class);
        fx = mockConstruction(CapturePointFX.class);

        final CuboidRegion region = mock(CuboidRegion.class);
        when(region.getMin()).thenReturn(new Location(world, 0, 64, 0));
        when(region.getMax()).thenReturn(new Location(world, 10, 70, 10));
        when(region.getWorld()).thenReturn(world);
        when(region.contains(any(Location.class))).thenAnswer(call -> call.<Location>getArgument(0).getX() <= 10);

        final DominationConfiguration configuration = mock(DominationConfiguration.class);
        final SecondsToCaptureAttribute seconds = create(SecondsToCaptureAttribute.class);
        seconds.setValue(SECONDS_TO_CAPTURE);
        when(configuration.getSecondsToCaptureAttribute()).thenReturn(seconds);
        when(configuration.getCapturePointScoreAttribute()).thenReturn(create(CapturePointScoreAttribute.class));

        point = new CapturePoint("Mid", region, controller, configuration, mock(StatManager.class),
                mock(ClientManager.class), mock(Domination.class));
    }

    @AfterEach
    void tearDown() {
        fx.close();
        blocks.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("one player alone takes a neutral point in the configured time")
    void onePlayerTakesANeutralPoint() {
        point.addPlayer(onPoint(), red);

        tick(10);
        assertEquals(CapturePoint.State.CAPTURING, point.getState());
        assertEquals(0.5, point.getCaptureProgress(), 1e-9);
        assertNull(point.getOwningTeam());

        tick(10);
        assertEquals(CapturePoint.State.CAPTURED, point.getState());
        assertEquals(red, point.getOwningTeam());
        assertNull(point.getCapturingTeam());
        verify(blocks.constructed().getFirst()).capture(red);
    }

    @Test
    @DisplayName("two players take it twice as fast")
    void morePlayersCaptureFaster() {
        point.addPlayer(onPoint(), red);
        point.addPlayer(onPoint(), red);

        tick(9);
        assertNull(point.getOwningTeam());
        // Ten steps of 0.1 add up to just under 1.0, so the capture can land one tick after the half second
        tick(2);

        assertEquals(red, point.getOwningTeam());
    }

    @Test
    @DisplayName("two teams on the point freeze its progress")
    void twoTeamsFreezeIt() {
        point.addPlayer(onPoint(), red);
        tick(5);
        final double progress = point.getCaptureProgress();

        point.addPlayer(onPoint(), blue);
        tick(20);

        assertEquals(progress, point.getCaptureProgress(), 1e-9);
        assertEquals(CapturePoint.State.CAPTURING, point.getState());
        assertNull(point.getOwningTeam());
    }

    @Test
    @DisplayName("an opposing team wears an owned point down to neutral, and only then may take it")
    void anOpposingTeamWearsItDown() {
        final Player redPlayer = onPoint();
        point.addPlayer(redPlayer, red);
        tick(20);
        leave(redPlayer);

        point.addPlayer(onPoint(), blue);
        tick(10);
        assertEquals(red, point.getOwningTeam(), "half worn down");
        assertEquals(0.5, point.getCaptureProgress(), 1e-9);

        tick(10);
        assertNull(point.getOwningTeam());
        verify(blocks.constructed().getFirst()).uncapture();
    }

    @Test
    @DisplayName("the owner returning holds the point at full")
    void theOwnerHoldsIt() {
        point.addPlayer(onPoint(), red);
        tick(20);

        tick(5);

        assertEquals(1.0, point.getCaptureProgress());
        assertEquals(CapturePoint.State.CAPTURED, point.getState());
    }

    @Test
    @DisplayName("an empty point drifts back: a half-taken neutral one to nothing, a worn owned one to full")
    void anEmptyPointDriftsBack() {
        final Player capturer = onPoint();
        point.addPlayer(capturer, red);
        tick(10);
        leave(capturer);

        tick(1);
        assertEquals(CapturePoint.State.REVERTING, point.getState());
        tick(20);
        assertEquals(0.0, point.getCaptureProgress());
        assertEquals(CapturePoint.State.NEUTRAL, point.getState());

        final Player owner = onPoint();
        point.addPlayer(owner, red);
        tick(20);
        leave(owner);
        final Player raider = onPoint();
        point.addPlayer(raider, blue);
        tick(5);
        leave(raider);

        tick(10);
        assertEquals(1.0, point.getCaptureProgress());
        assertEquals(CapturePoint.State.CAPTURED, point.getState());
        assertEquals(red, point.getOwningTeam());
    }

    @Test
    @DisplayName("an owned point scores for its owner every half second, and a neutral one for nobody")
    void anOwnedPointScores() {
        tick(20);
        verify(controller, never()).addPoints(any(), anyInt());

        point.addPlayer(onPoint(), red);
        tick(40);

        // Half the configured score, twice a second
        verify(controller, atLeastOnce()).addPoints(eq(red), eq(4));
    }

    @Test
    @DisplayName("a player who walks off the point or into another world no longer counts")
    void leavingThePointStopsCounting() {
        final Player player = onPoint();
        point.addPlayer(player, red);

        player.teleport(new Location(world, 50, 64, 50));
        tick(1);

        assertTrue(point.getPlayersOnPoint().isEmpty());
        assertFalse(point.isInRange(new Location(server.addSimpleWorld("elsewhere"), 1, 64, 1)));
        assertTrue(point.isInRange(new Location(world, 1, 64, 1)));
    }

    /**
     * A connected player standing on the point. MockBukkit's players do not implement isConnected, which the point
     * checks every tick, so these are plain mocks the test moves around.
     */
    private Player onPoint() {
        final Player player = mock(Player.class);
        final AtomicReference<Location> location = new AtomicReference<>(new Location(world, 5, 65, 5));
        when(player.getLocation()).thenAnswer(call -> location.get());
        when(player.teleport(any(Location.class))).thenAnswer(call -> {
            location.set(call.getArgument(0));
            return true;
        });
        when(player.isConnected()).thenReturn(true);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        players.add(player);
        return player;
    }

    private void leave(Player player) {
        player.teleport(new Location(world, 50, 64, 50));
    }

    private void tick(int ticks) {
        for (int i = 0; i < ticks; i++) {
            server.getScheduler().performOneTick();
            point.tick();
        }
    }

    private static <T> T create(Class<T> type) throws Exception {
        final Constructor<T> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }
}
