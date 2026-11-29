package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.network.ProtocolVersion;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import com.velocitypowered.api.scheduler.Scheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.slf4j.helpers.NOPLogger;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("An outdated proxy closing")
class ProxyDrainTest {

    private static final InetSocketAddress PUBLIC = InetSocketAddress.createUnresolved("betterpvp.net", 25565);
    private static final int SERVICE_EXIT_SECONDS = 35;

    private final ProxyServer proxy = mock(ProxyServer.class);
    private final Player player = mock(Player.class);
    private final ServiceExit serviceExit = mock(ServiceExit.class);

    @BeforeEach
    void setUp() {
        final Scheduler scheduler = mock(Scheduler.class);
        final Scheduler.TaskBuilder builder = mock(Scheduler.TaskBuilder.class, RETURNS_SELF);
        when(builder.schedule()).thenReturn(mock(ScheduledTask.class));
        when(scheduler.buildTask(any(), any(Runnable.class))).thenReturn(builder);
        when(proxy.getScheduler()).thenReturn(scheduler);
        when(proxy.getAllPlayers()).thenReturn(List.of(player));
        when(proxy.getPlayerCount()).thenReturn(1);
        when(player.getProtocolVersion()).thenReturn(ProtocolVersion.MINECRAFT_1_21);
    }

    private ProxyDrain drain(int countdownSeconds, Optional<InetSocketAddress> publicAddress) {
        return new ProxyDrain(new Object(), proxy, "proxy-a", countdownSeconds, publicAddress, serviceExit,
                SERVICE_EXIT_SECONDS, NOPLogger.NOP_LOGGER);
    }

    private static void ticks(ProxyDrain drain, int count) {
        for (int second = 0; second < count; second++) {
            drain.tick();
        }
    }

    @Nested
    @DisplayName("with a public address")
    class WithPublicAddress {

        @Test
        @DisplayName("leaves the load balancer before it moves anyone")
        void leavesServiceFirst() {
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, SERVICE_EXIT_SECONDS + 1);

            final InOrder order = inOrder(serviceExit, player);
            order.verify(serviceExit).leave();
            order.verify(player).transferToHost(PUBLIC);
        }

        @Test
        @DisplayName("waits for the load balancer to let go even with no countdown, then transfers players")
        void waitsThenTransfers() {
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, SERVICE_EXIT_SECONDS);
            verify(player, never()).transferToHost(any());

            drain.tick();
            verify(player).transferToHost(PUBLIC);
            verify(player, never()).disconnect(any());
        }

        @Test
        @DisplayName("with no countdown, still warns in chat while it waits: at the start, 0:30 and 0:10")
        void warnsDuringTheWait() {
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, SERVICE_EXIT_SECONDS);

            final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
            verify(player, atLeastOnce()).sendMessage(sent.capture());
            assertTrue(sent.getAllValues().stream().allMatch(m -> isKey(m, "proxy.network.closing.countdown-move")));
            assertEquals(List.of("0:35", "0:30", "0:10"), times(sent.getAllValues()));
        }

        @Test
        @DisplayName("warns old clients that they will be disconnected, since they can't be moved")
        void warnsOldClientsOfDisconnect() {
            when(player.getProtocolVersion()).thenReturn(ProtocolVersion.MINECRAFT_1_20_3);
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            drain.tick();

            verify(player).sendMessage(argThat(message -> isKey(message, "proxy.network.closing.countdown")));
        }

        @Test
        @DisplayName("disconnects clients older than 1.20.5, which can't be transferred")
        void disconnectsOldClients() {
            when(player.getProtocolVersion()).thenReturn(ProtocolVersion.MINECRAFT_1_20_3);
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, SERVICE_EXIT_SECONDS + 1);

            verify(player, never()).transferToHost(any());
            verify(player).disconnect(argThat(message -> isKey(message, "proxy.network.closing.reconnect")));
        }

        @Test
        @DisplayName("a two minute countdown warns that players will be moved, at 2:00, 1:00, 0:30 and 0:10")
        void warnsOfTheMove() {
            final ProxyDrain drain = drain(120, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, 120);

            final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
            verify(player, atLeastOnce()).sendMessage(sent.capture());
            assertTrue(sent.getAllValues().stream().allMatch(m -> isKey(m, "proxy.network.closing.countdown-move")));
            assertEquals(List.of("2:00", "1:00", "0:30", "0:10"), times(sent.getAllValues()));
            verify(player, never()).transferToHost(any());

            drain.tick();
            verify(player).transferToHost(PUBLIC);
        }

        @Test
        @DisplayName("stops once the moved players have gone")
        void stopsWhenEmpty() {
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, SERVICE_EXIT_SECONDS + 1);
            verify(proxy, never()).shutdown(any(Component.class));

            when(proxy.getPlayerCount()).thenReturn(0);
            drain.tick();
            verify(proxy).shutdown(any(Component.class));
        }

        @Test
        @DisplayName("stops after a short grace if a moved player never leaves")
        void stopsAfterGrace() {
            final ProxyDrain drain = drain(0, Optional.of(PUBLIC));
            drain.start();
            ticks(drain, SERVICE_EXIT_SECONDS + 1);
            ticks(drain, ProxyDrain.GRACE_SECONDS);
            verify(proxy, never()).shutdown(any(Component.class));

            drain.tick();
            verify(proxy).shutdown(any(Component.class));
        }
    }

    @Nested
    @DisplayName("with no public address")
    class WithoutPublicAddress {

        @Test
        @DisplayName("with a countdown, warns its players first, then disconnects them to reconnect and stops")
        void warnsThenDisconnects() {
            final ProxyDrain drain = drain(120, Optional.empty());
            drain.start();
            ticks(drain, 120);

            verify(player, atLeastOnce()).sendMessage(argThat(message -> isKey(message, "proxy.network.closing.countdown")));
            verify(player, never()).disconnect(any());

            drain.tick();
            verify(player).disconnect(argThat(message -> isKey(message, "proxy.network.closing.reconnect")));
            verify(player, never()).transferToHost(any());
            verify(proxy).shutdown(any(Component.class));
        }

        @Test
        @DisplayName("a two minute countdown warns at 2:00, 1:00, 0:30 and 0:10, and nowhere else")
        void warnsAtFixedTimes() {
            final ProxyDrain drain = drain(120, Optional.empty());
            drain.start();
            ticks(drain, 120);

            final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
            verify(player, atLeastOnce()).sendMessage(sent.capture());
            assertEquals(List.of("2:00", "1:00", "0:30", "0:10"), times(sent.getAllValues()));
        }

        @Test
        @DisplayName("with no countdown, as with instant rollouts, disconnects at once with no warning")
        void noCountdownDisconnectsAtOnce() {
            final ProxyDrain drain = drain(0, Optional.empty());
            drain.start();
            drain.tick();

            verify(serviceExit).leave();
            verify(player, never()).sendMessage(any(Component.class));
            verify(player).disconnect(any());
            verify(proxy).shutdown(any(Component.class));
        }
    }

    @Test
    @DisplayName("turns away arrivals once it is closing")
    void refusesArrivals() {
        final ProxyDrain drain = drain(120, Optional.of(PUBLIC));
        final PreLoginEvent before = mock(PreLoginEvent.class);
        drain.onPreLogin(before);
        verify(before, never()).setResult(any());

        drain.start();
        assertTrue(drain.isDraining());
        final PreLoginEvent during = mock(PreLoginEvent.class);
        drain.onPreLogin(during);
        verify(during).setResult(argThat(result -> !result.isAllowed()));
    }

    private static boolean isKey(Component message, String key) {
        return message instanceof TranslatableComponent translatable && translatable.key().equals(key);
    }

    /** The countdown times a player was shown, such as {@code 2:00}, found anywhere in the messages they got. */
    private static List<String> times(List<Component> messages) {
        final List<String> times = new ArrayList<>();
        messages.forEach(message -> collectTimes(message, times));
        return times;
    }

    private static void collectTimes(Component component, List<String> times) {
        if (component instanceof TextComponent text && text.content().matches("\\d+:\\d\\d")) {
            times.add(text.content());
        }
        if (component instanceof TranslatableComponent translatable) {
            translatable.arguments().forEach(argument -> collectTimes(argument.asComponent(), times));
        }
        component.children().forEach(child -> collectTimes(child, times));
    }
}
