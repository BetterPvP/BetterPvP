package me.mykindos.betterpvp.game.impl.ctf.model;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.ctf.controller.FlagInventoryCache;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.MockedConstruction;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A Capture the Flag flag: it sits at its base until an opponent takes it, follows its carrier, lies where the carrier
 * fell for twelve seconds and then goes home, and goes home at once when captured.
 */
@DisplayName("A flag")
class FlagTest {

    private ServerMock server;
    private World world;
    private MockedConstruction<FlagBlock> blocks;
    private MockedConstruction<FlagFX> fx;
    private MockedConstruction<FlagPlayerHandler> handlers;
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private Flag flag;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        // The banner, the carrier's hotbar and the particles each need a running match, which these rules do not
        blocks = mockConstruction(FlagBlock.class);
        fx = mockConstruction(FlagFX.class);
        handlers = mockConstruction(FlagPlayerHandler.class);
        flag = create(red);
    }

    @AfterEach
    void tearDown() {
        handlers.close();
        fx.close();
        blocks.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("starts at the centre of its base block and can be taken")
    void startsAtItsBase() {
        assertEquals(Flag.State.AT_BASE, flag.getState());
        assertEquals(new Location(world, 10.5, 64.5, 20.5), flag.getBaseLocation());
        assertEquals(flag.getBaseLocation(), flag.getCurrentLocation());
        assertTrue(flag.canPickup());
    }

    @Test
    @DisplayName("is a banner in its team's colour")
    void isABannerInItsColour() {
        assertEquals(Material.RED_BANNER, flag.getMaterial());
        assertEquals(Material.BLUE_BANNER, create(blue).getMaterial());
        final Team green = new Team(new TeamProperties(4, "Green", NamedTextColor.GREEN, NamedTextColor.DARK_GREEN,
                DyeColor.GREEN, false), new HashSet<>());
        assertEquals(Material.WHITE_BANNER, create(green).getMaterial());
    }

    @Test
    @DisplayName("taken by an opponent, it is carried and cannot be taken again")
    void takenByAnOpponent() {
        final Player carrier = player(5, 64, 5);

        flag.pickup(blue, carrier);

        assertEquals(Flag.State.PICKED_UP, flag.getState());
        assertSame(carrier, flag.getHolder());
        assertSame(blue, flag.getHolderTeam());
        assertFalse(flag.canPickup());
        assertThrows(IllegalStateException.class, () -> flag.pickup(blue, player(0, 64, 0)));
        verify(display()).pickup(carrier);
        verify(handler()).pickUp(carrier);
        verify(effects()).playPickupEffects(carrier, blue);
    }

    @Test
    @DisplayName("follows its carrier and keeps the carrier marked every tick")
    void followsItsCarrier() {
        final Player carrier = player(5, 64, 5);
        flag.pickup(blue, carrier);
        final Location moved = new Location(world, 40, 70, 40);
        when(carrier.getLocation()).thenReturn(moved);

        flag.tick();

        assertEquals(moved, flag.getCurrentLocation());
        verify(handler()).tick(carrier);
        verify(effects()).tick();
        verify(display()).tick();
    }

    @Test
    @DisplayName("dropped, it lies where it fell, frees its carrier, and cannot be grabbed back in the same instant")
    void droppedItLiesWhereItFell() {
        final Player carrier = player(5, 64, 5);
        flag.pickup(blue, carrier);
        final Location fell = new Location(world, 30, 64, 30);

        flag.drop(fell);

        assertEquals(Flag.State.DROPPED, flag.getState());
        assertEquals(fell, flag.getCurrentLocation());
        assertNull(flag.getHolder());
        assertNull(flag.getHolderTeam());
        assertFalse(flag.canPickup(), "the flag a carrier just dropped is picked straight back up");
        verify(display()).drop(fell);
        verify(handler()).drop(carrier);
        verify(effects()).playDropEffects(carrier, blue);
    }

    @Test
    @DisplayName("a flag nobody carries cannot be dropped")
    void onlyACarriedFlagDrops() {
        flag.drop(new Location(world, 30, 64, 30));

        assertEquals(Flag.State.AT_BASE, flag.getState());
        verify(display(), never()).drop(any());
    }

    @Test
    @DisplayName("left on the ground, it goes home after twelve seconds")
    void aDroppedFlagGoesHome() {
        flag.pickup(blue, player(5, 64, 5));
        flag.drop(new Location(world, 30, 64, 30));

        tick(235);
        assertEquals(Flag.State.DROPPED, flag.getState());
        assertTrue(flag.getReturnCountdown() > 0 && flag.getReturnCountdown() < 0.3);

        // Twelve seconds of twentieths can land a tick either side of 240
        tick(7);
        assertEquals(Flag.State.AT_BASE, flag.getState());
        assertEquals(flag.getBaseLocation(), flag.getCurrentLocation());
        assertEquals(Flag.RETURN_COUNTDOWN, flag.getReturnCountdown());
        verify(display()).returnToBase();
        verify(effects()).playReturnEffects();
    }

    @Test
    @DisplayName("captured, it plays the capture for the carrier's team and goes home, taking itself off the carrier")
    void capturedItGoesHome() {
        final Player carrier = player(5, 64, 5);
        flag.pickup(blue, carrier);

        flag.capture();

        verify(effects()).playCaptureEffects(carrier, blue);
        assertEquals(Flag.State.AT_BASE, flag.getState());
        assertNull(flag.getHolder());
        verify(handler()).drop(carrier);
    }

    @Test
    @DisplayName("a flag already home is not sent home again")
    void aFlagAtHomeStaysPut() {
        flag.returnToBase();
        tick(300);

        verify(display(), never()).returnToBase();
        verify(effects(), never()).playReturnEffects();
    }

    @Test
    @DisplayName("set up, it registers its carrier's hat; torn down, it removes its banner and forgets its carrier")
    void setupAndTearDown() {
        flag.setup();
        verify(handler()).setup();

        flag.pickup(blue, player(5, 64, 5));
        flag.tearDown();

        verify(handler()).tearDown();
        verify(display()).destroy();
        assertNull(flag.getHolder());
        assertNull(flag.getHolderTeam());
    }

    private Flag create(Team team) {
        return new Flag(2f, team, new Location(world, 10, 64, 20), mock(FlagInventoryCache.class),
                mock(ClientManager.class), mock(PacketHatController.class), mock(EffectManager.class),
                mock(CaptureTheFlag.class), mock(StatManager.class));
    }

    private Player player(double x, double y, double z) {
        final Player player = mock(Player.class);
        when(player.getLocation()).thenReturn(new Location(world, x, y, z));
        return player;
    }

    private void tick(int ticks) {
        for (int i = 0; i < ticks; i++) {
            flag.tick();
        }
    }

    private FlagBlock display() {
        return blocks.constructed().getFirst();
    }

    private FlagFX effects() {
        return fx.constructed().getFirst();
    }

    private FlagPlayerHandler handler() {
        return handlers.constructed().getFirst();
    }
}
