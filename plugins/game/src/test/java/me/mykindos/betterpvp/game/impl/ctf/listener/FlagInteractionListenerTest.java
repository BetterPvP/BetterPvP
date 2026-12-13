package me.mykindos.betterpvp.game.impl.ctf.listener;

import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutManager;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.ctf.controller.FlagInventoryCache;
import me.mykindos.betterpvp.game.impl.ctf.controller.GameController;
import me.mykindos.betterpvp.game.impl.ctf.model.Flag;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * How flags change hands in Capture the Flag: walking onto the enemy's flag takes it, carrying it home to your own
 * base captures it, and pressing drop puts it down.
 */
@DisplayName("Flag interactions")
class FlagInteractionListenerTest {

    private final CaptureTheFlag game = mock(CaptureTheFlag.class);
    private final GameController controller = mock(GameController.class);
    private final PlayerController playerController = mock(PlayerController.class);
    private final FlagInventoryCache carrying = mock(FlagInventoryCache.class);
    private final StatManager stats = mock(StatManager.class);
    private final HotBarLayoutManager layouts = mock(HotBarLayoutManager.class);
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private final Map<Team, Flag> flags = new HashMap<>();
    private ServerMock server;
    private World world;
    private Flag redFlag;
    private Flag blueFlag;
    private FlagInteractionListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        redFlag = flag(red, new Location(world, 0.5, 64, 0.5));
        blueFlag = flag(blue, new Location(world, 50.5, 64, 50.5));
        when(controller.getFlags()).thenReturn(flags);
        when(controller.getFlag(red)).thenReturn(redFlag);
        when(controller.getFlag(blue)).thenReturn(blueFlag);
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        listener = new FlagInteractionListener(plugin, game, controller, playerController, carrying, stats, layouts);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("walking onto the enemy flag takes it")
    void walkingOntoTheEnemyFlagTakesIt() {
        final PlayerMock player = redPlayer();

        listener.onPickup(moveTo(player, 50.5, 64, 50.5));

        verify(blueFlag).pickup(red, player);
        verify(redFlag, never()).pickup(any(), any());
    }

    @Test
    @DisplayName("a player can't take their own flag, one on cooldown, or one out of reach")
    void ownCoolingOrDistantFlagsStay() {
        final PlayerMock player = redPlayer();
        listener.onPickup(moveTo(player, 0.5, 64, 0.5));
        listener.onPickup(moveTo(player, 45.5, 64, 45.5));
        when(blueFlag.canPickup()).thenReturn(false);
        listener.onPickup(moveTo(player, 50.5, 64, 50.5));

        verify(redFlag, never()).pickup(any(), any());
        verify(blueFlag, never()).pickup(any(), any());
    }

    @Test
    @DisplayName("a spectator, or a player already carrying a flag, takes nothing")
    void spectatorsAndCarriersTakeNothing() {
        final PlayerMock spectator = redPlayer();
        spectator.setGameMode(GameMode.SPECTATOR);
        listener.onPickup(moveTo(spectator, 50.5, 64, 50.5));
        final PlayerMock carrier = redPlayer();
        when(carrying.hasCache(carrier)).thenReturn(true);
        listener.onPickup(moveTo(carrier, 50.5, 64, 50.5));

        verify(blueFlag, never()).pickup(any(), any());
    }

    @Test
    @DisplayName("carrying the enemy flag to your own base captures it and credits the carrier")
    void carryingItHomeCaptures() {
        final PlayerMock carrier = carrier();

        listener.onCapture(moveTo(carrier, 1.5, 64, 0.5));

        verify(blueFlag).capture();
        verify(controller).scoreCapture(red, blueFlag);
        verify(stats).incrementGameMapStat(eq(carrier.getUniqueId()), any(), eq(1L));
        verify(layouts).applyPlayerLayout(carrier);
    }

    @Test
    @DisplayName("a capture in sudden death also counts as a sudden death capture")
    void suddenDeathCapturesCountTwice() {
        when(controller.isSuddenDeath()).thenReturn(true);
        final PlayerMock carrier = carrier();

        listener.onCapture(moveTo(carrier, 1.5, 64, 0.5));

        verify(stats, times(2)).incrementGameMapStat(eq(carrier.getUniqueId()), any(), eq(1L));
    }

    @Test
    @DisplayName("nothing is captured away from base, by a dead player, or without a flag in hand")
    void noCaptureAwayFromBaseDeadOrEmptyHanded() {
        final PlayerMock carrier = carrier();
        listener.onCapture(moveTo(carrier, 10.5, 64, 0.5));
        alive(carrier, false);
        listener.onCapture(moveTo(carrier, 1.5, 64, 0.5));
        final PlayerMock emptyHanded = redPlayer();
        listener.onCapture(moveTo(emptyHanded, 1.5, 64, 0.5));

        verify(controller, never()).scoreCapture(any(), any());
        verify(stats, never()).incrementGameMapStat(any(), any(), anyLong());
    }

    @Test
    @DisplayName("pressing drop puts the carried flag down where the carrier stands, a tick later")
    void pressingDropPutsItDown() {
        final PlayerMock carrier = carrier();
        carrier.teleport(new Location(world, 20.5, 64, 20.5));

        listener.onDrop(new PlayerDropItemEvent(carrier, mock(Item.class)));
        verify(blueFlag, never()).drop(any());
        server.getScheduler().performOneTick();

        verify(blueFlag).drop(carrier.getLocation());
    }

    private Flag flag(Team team, Location base) {
        final Flag flag = mock(Flag.class);
        when(flag.getTeam()).thenReturn(team);
        when(flag.getBaseLocation()).thenReturn(base);
        when(flag.getCurrentLocation()).thenReturn(base);
        when(flag.getSize()).thenReturn(2f);
        when(flag.canPickup()).thenReturn(true);
        flags.put(team, flag);
        return flag;
    }

    private PlayerMock redPlayer() {
        final PlayerMock player = server.addPlayer();
        when(game.getPlayerTeam(player)).thenReturn(red);
        alive(player, true);
        return player;
    }

    /** A red player carrying the blue flag. */
    private PlayerMock carrier() {
        final PlayerMock player = redPlayer();
        when(carrying.hasCache(player)).thenReturn(true);
        when(blueFlag.getHolder()).thenReturn(player);
        return player;
    }

    private void alive(PlayerMock player, boolean alive) {
        final Participant participant = mock(Participant.class);
        when(participant.isAlive()).thenReturn(alive);
        when(playerController.getParticipant(player)).thenReturn(participant);
    }

    private PlayerMoveEvent moveTo(PlayerMock player, double x, double y, double z) {
        final Location from = new Location(world, x + 5, y, z + 5);
        final Location to = new Location(world, x, y, z);
        player.teleport(to);
        return new PlayerMoveEvent(player, from, to);
    }

}
