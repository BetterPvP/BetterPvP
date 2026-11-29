package me.mykindos.betterpvp.core.framework.agones;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Draining a server before it stops")
class ServerDrainTest {

    private final List<Player> online = new ArrayList<>();
    private final AgonesLifecycle lifecycle = mock(AgonesLifecycle.class);
    private final DrainRoute route = mock(DrainRoute.class);
    private final PlayerTransfer transfer = mock(PlayerTransfer.class);
    private final PluginManager plugins = mock(PluginManager.class);
    private MockedStatic<Bukkit> bukkit;
    private ServerDrain drain;

    @BeforeEach
    void setUp() throws Exception {
        final BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTaskTimer(any(Core.class), any(Runnable.class), anyLong(), anyLong()))
                .thenReturn(mock(BukkitTask.class));

        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(call -> List.copyOf(online));
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of());
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);

        final NetworkLayer network = mock(NetworkLayer.class);
        when(network.transfer()).thenReturn(transfer);
        drain = new ServerDrain(mock(Core.class), lifecycle, AgonesSdk.at(URI.create("http://localhost:1/")), network,
                route);
        setField("drainSeconds", 30);
        setField("countdownSeconds", 120);

        for (int i = 0; i < 2; i++) {
            final Player player = mock(Player.class);
            when(player.locale()).thenReturn(Locale.ENGLISH);
            online.add(player);
        }
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("Players are moved off before the server stops")
    void playersMoveBeforeStop() {
        final List<Player> players = List.copyOf(online);
        drain.drain();

        verify(plugins).callEvent(any(ServerDrainEvent.class));
        bukkit.verify(Bukkit::savePlayers);
        verify(route).sendOn(players);

        drain.checkEmpty();
        verify(lifecycle, never()).shutdown();
        bukkit.verify(Bukkit::shutdown, never());

        online.clear();
        drain.checkEmpty();
        final InOrder order = inOrder(route, lifecycle);
        order.verify(route).sendOn(players);
        order.verify(lifecycle).shutdown();
        bukkit.verify(Bukkit::shutdown);
    }

    @Test
    @DisplayName("A server that cannot empty kicks whoever is left as closing, then stops")
    void timesOut() throws Exception {
        setField("drainSeconds", 0);
        final List<Player> left = List.copyOf(online);
        drain.drain();
        drain.checkEmpty();

        for (Player player : left) {
            verify(player).kick(argThat(reason -> reason instanceof TranslatableComponent translatable
                    && translatable.key().equals(ServerKicks.CLOSING)), eq(PlayerKickEvent.Cause.PLUGIN));
        }
        final InOrder order = inOrder(left.get(0), lifecycle);
        order.verify(left.get(0)).kick(any(Component.class), any(PlayerKickEvent.Cause.class));
        order.verify(lifecycle).shutdown();
        bukkit.verify(Bukkit::shutdown);
    }

    @Test
    @DisplayName("A server that empties in time kicks nobody")
    void emptiedServerKicksNobody() {
        final List<Player> players = List.copyOf(online);
        drain.drain();
        online.clear();
        drain.checkEmpty();

        players.forEach(player -> verify(player, never()).kick(any(Component.class), any(PlayerKickEvent.Cause.class)));
    }

    @Test
    @DisplayName("A draining server refuses arrivals")
    void refusesArrivals() {
        final AsyncPlayerPreLoginEvent before = mock(AsyncPlayerPreLoginEvent.class);
        drain.onArrival(before);
        verify(before, never()).disallow(any(AsyncPlayerPreLoginEvent.Result.class), any(Component.class));

        drain.drain();
        assertTrue(drain.isDraining());
        final AsyncPlayerPreLoginEvent during = mock(AsyncPlayerPreLoginEvent.class);
        drain.onArrival(during);
        verify(during).disallow(eq(AsyncPlayerPreLoginEvent.Result.KICK_OTHER), any(Component.class));
    }

    @Test
    @DisplayName("Draining twice moves players once")
    void drainsOnce() {
        drain.drain();
        drain.drain();
        verify(route).sendOn(any());
    }

    @Test
    @DisplayName("A countdown tells players they are moving and takes nobody new, then moves them when it runs out")
    void countsDownThenMoves() {
        final List<Player> players = List.copyOf(online);
        drain.drainAfterCountdown();

        assertTrue(drain.isDraining());
        final AsyncPlayerPreLoginEvent arrival = mock(AsyncPlayerPreLoginEvent.class);
        drain.onArrival(arrival);
        verify(arrival).disallow(eq(AsyncPlayerPreLoginEvent.Result.KICK_OTHER), any(Component.class));

        for (int second = 0; second < 120; second++) {
            drain.tick();
        }
        verify(route, never()).sendOn(any());
        players.forEach(player -> verify(player, atLeastOnce()).sendMessage(any(Component.class)));

        drain.tick();
        verify(route).sendOn(players);
    }

    @Test
    @DisplayName("A two minute countdown warns at 2:00, 1:00, 0:30 and 0:10, and nowhere else")
    void warnsAtFixedTimes() {
        final Player player = online.get(0);
        drain.drainAfterCountdown();
        for (int second = 0; second < 120; second++) {
            drain.tick();
        }

        final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        verify(player, atLeastOnce()).sendMessage(sent.capture());
        assertEquals(List.of("2:00", "1:00", "0:30", "0:10"), times(sent.getAllValues()));
    }

    @Test
    @DisplayName("A countdown on an empty server drains at once")
    void emptyServerSkipsCountdown() {
        online.clear();
        drain.drainAfterCountdown();
        drain.checkEmpty();

        verify(lifecycle).shutdown();
        bukkit.verify(Bukkit::shutdown);
    }

    @Test
    @DisplayName("With no countdown set, as with automatic rollouts, players are moved at once")
    void noCountdownMovesAtOnce() throws Exception {
        setField("countdownSeconds", 0);
        final List<Player> players = List.copyOf(online);
        drain.drainAfterCountdown();

        verify(route).sendOn(players);
    }

    @Test
    @DisplayName("Draining during a countdown moves players now, and only once")
    void drainCutsCountdownShort() {
        drain.drainAfterCountdown();
        drain.drainAfterCountdown();
        drain.drain();
        drain.drain();

        verify(route).sendOn(any());
    }

    @Test
    @DisplayName("A stop that skipped the drain still hands every player to the proxy as closing")
    void stopHandsPlayersToTheProxy() {
        when(transfer.isAvailable()).thenReturn(true);
        drain.closeForShutdown();

        for (Player player : online) {
            verify(player).kick(argThat(reason -> reason instanceof TranslatableComponent translatable
                    && translatable.key().equals(ServerKicks.CLOSING)), eq(PlayerKickEvent.Cause.PLUGIN));
        }
    }

    @Test
    @DisplayName("A server that cannot send players anywhere leaves Paper's own stop alone")
    void loneServerStopsAsUsual() {
        drain.closeForShutdown();

        online.forEach(player -> verify(player, never()).kick(any(Component.class), any(PlayerKickEvent.Cause.class)));
    }

    private void setField(String name, Object value) throws Exception {
        final Field field = ServerDrain.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(drain, value);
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
