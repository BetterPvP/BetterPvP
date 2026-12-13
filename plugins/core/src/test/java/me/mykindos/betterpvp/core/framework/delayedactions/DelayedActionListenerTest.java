package me.mykindos.betterpvp.core.framework.delayedactions;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanCoreTeleportEvent;
import me.mykindos.betterpvp.core.framework.delayedactions.events.PlayerDelayedActionEvent;
import me.mykindos.betterpvp.core.utilities.model.display.title.TitleQueue;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A delayed action, such as a teleport home, runs once its delay passes, unless the player takes damage or leaves
 * their block first. A player has one at a time, and a countdown shows while it waits.
 */
class DelayedActionListenerTest {

    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final TitleQueue titles = mock(TitleQueue.class);
    private final AtomicInteger ran = new AtomicInteger();
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private DelayedActionListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("delayed");
        player = server.addPlayer();
        player.teleport(new Location(world, 0.5, 64, 0.5));
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getTitleQueue()).thenReturn(titles);
        when(clientManager.search().online(any(Player.class)).getGamer()).thenReturn(gamer);
        listener = new DelayedActionListener(mock(Core.class), clientManager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theActionRunsOnceItsDelayHasPassed() throws InterruptedException {
        start(delayed(0.05));
        listener.onDelayedActionUpdate();
        assertEquals(0, ran.get(), "still waiting");

        Thread.sleep(80);
        listener.onDelayedActionUpdate();
        listener.onDelayedActionUpdate();

        assertEquals(1, ran.get());
    }

    @Test
    void aPlayerHasOneDelayedActionAtATime() {
        start(delayed(10));

        final PlayerDelayedActionEvent second = delayed(10);
        listener.onDuplicateDelayedAction(second);

        assertTrue(second.isCancelled());
    }

    @Test
    void aCancelledActionIsNotTracked() throws InterruptedException {
        final PlayerDelayedActionEvent cancelled = delayed(0);
        cancelled.setCancelled(true);
        listener.onDelayedAction(cancelled);

        Thread.sleep(5);
        listener.onDelayedActionUpdate();

        assertEquals(0, ran.get());
        final PlayerDelayedActionEvent next = delayed(10);
        listener.onDuplicateDelayedAction(next);
        assertFalse(next.isCancelled());
    }

    @Test
    void takingDamageCancelsIt() throws InterruptedException {
        start(delayed(0.01));

        listener.onDamage(new DamageEvent(player, null, null, mock(DamageSource.class),
                mock(DamageCause.class), 1));
        Thread.sleep(20);
        listener.onDelayedActionUpdate();

        assertEquals(0, ran.get());
        verify(titles).add(eq(9), any());
    }

    @Test
    void leavingTheBlockCancelsItButLookingAroundDoesNot() throws InterruptedException {
        start(delayed(0.03));
        final Location here = player.getLocation();

        final Location turned = here.clone();
        turned.setYaw(90);
        listener.onMove(new PlayerMoveEvent(player, here, turned));
        final Location shuffled = here.clone().add(0.3, 0, 0.3);
        listener.onMove(new PlayerMoveEvent(player, here, shuffled));
        verify(titles, never()).add(anyInt(), any());

        listener.onMove(new PlayerMoveEvent(player, here, here.clone().add(1, 0, 0)));
        Thread.sleep(40);
        listener.onDelayedActionUpdate();

        assertEquals(0, ran.get());
        verify(titles).add(eq(9), any());
    }

    @Test
    void beingTeleportedAwayCancelsIt() {
        start(delayed(10));
        final Location here = player.getLocation();

        listener.onTeleport(new PlayerTeleportEvent(player, here, here.clone().add(50, 0, 0)));

        final PlayerDelayedActionEvent next = delayed(10);
        listener.onDuplicateDelayedAction(next);
        assertFalse(next.isCancelled(), "the old one is gone");
    }

    @Test
    void aCountdownShowsWhileItWaits() {
        final ClanCoreTeleportEvent teleport = new ClanCoreTeleportEvent(player, ran::incrementAndGet);
        teleport.setDelayInSeconds(10);
        start(teleport);

        listener.onDelayedActionUpdate();
        listener.onDelayedActionUpdate();

        verify(titles, times(2)).add(eq(10), any());
    }

    @Test
    void aSilentActionShowsNoCountdown() {
        start(delayed(10));

        listener.onDelayedActionUpdate();

        verify(titles, never()).add(anyInt(), any());
    }

    private void start(PlayerDelayedActionEvent event) {
        listener.onDuplicateDelayedAction(event);
        listener.onDelayedAction(event);
    }

    private PlayerDelayedActionEvent delayed(double seconds) {
        final PlayerDelayedActionEvent event = new PlayerDelayedActionEvent(player, ran::incrementAndGet);
        event.setDelayInSeconds(seconds);
        event.setTitleText("Home");
        event.setSubtitleText("going home");
        return event;
    }
}
