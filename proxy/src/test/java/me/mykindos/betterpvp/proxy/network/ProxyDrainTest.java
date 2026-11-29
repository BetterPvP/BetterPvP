package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import com.velocitypowered.api.scheduler.Scheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.helpers.NOPLogger;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("An outdated proxy closing")
class ProxyDrainTest {

    private final ProxyServer proxy = mock(ProxyServer.class);
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        final Scheduler scheduler = mock(Scheduler.class);
        final Scheduler.TaskBuilder builder = mock(Scheduler.TaskBuilder.class, RETURNS_SELF);
        when(builder.schedule()).thenReturn(mock(ScheduledTask.class));
        when(scheduler.buildTask(any(), any(Runnable.class))).thenReturn(builder);
        when(proxy.getScheduler()).thenReturn(scheduler);
        when(proxy.getAllPlayers()).thenReturn(List.of(player));
        when(proxy.getPlayerCount()).thenReturn(1);
    }

    @Test
    @DisplayName("with a countdown, warns its players first, then disconnects them to reconnect and stops")
    void warnsThenDisconnects() {
        final ProxyDrain drain = new ProxyDrain(new Object(), proxy, "proxy-a", 120, NOPLogger.NOP_LOGGER);
        drain.start();
        for (int second = 0; second < 120; second++) {
            drain.tick();
        }

        verify(player, atLeastOnce()).sendMessage(argThat(message -> isKey(message, "proxy.network.closing.countdown")));
        verify(player, never()).disconnect(any());

        drain.tick();
        verify(player).disconnect(argThat(message -> isKey(message, "proxy.network.closing.reconnect")));
        verify(proxy).shutdown(any(Component.class));
    }

    @Test
    @DisplayName("a two minute countdown warns at 2:00, 1:00, 0:30 and 0:10, and nowhere else")
    void warnsAtFixedTimes() {
        final ProxyDrain drain = new ProxyDrain(new Object(), proxy, "proxy-a", 120, NOPLogger.NOP_LOGGER);
        drain.start();
        for (int second = 0; second < 120; second++) {
            drain.tick();
        }

        final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        verify(player, atLeastOnce()).sendMessage(sent.capture());
        assertEquals(List.of("2:00", "1:00", "0:30", "0:10"), times(sent.getAllValues()));
    }

    @Test
    @DisplayName("with no countdown, as with automatic rollouts, disconnects at once with no warning")
    void noCountdownDisconnectsAtOnce() {
        final ProxyDrain drain = new ProxyDrain(new Object(), proxy, "proxy-a", 0, NOPLogger.NOP_LOGGER);
        drain.start();
        drain.tick();

        verify(player, never()).sendMessage(any(Component.class));
        verify(player).disconnect(any());
        verify(proxy).shutdown(any(Component.class));
    }

    @Test
    @DisplayName("turns away arrivals once it is closing")
    void refusesArrivals() {
        final ProxyDrain drain = new ProxyDrain(new Object(), proxy, "proxy-a", 120, NOPLogger.NOP_LOGGER);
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
