package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.ChannelMessageSink;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.proxy.ProxyTranslations;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The build mod on our network")
class BuildModListenerTest {

    private final BuildTrips trips = mock(BuildTrips.class);
    private final Player player = mock(Player.class);
    private final AtomicLong clock = new AtomicLong();
    private final BuildModListener listener = new BuildModListener(trips, clock::get);

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    }

    @BeforeAll
    static void translate() throws IOException {
        ProxyTranslations.register();
    }

    private void makeBuilder() {
        when(player.hasPermission(BuildAccess.JOIN)).thenReturn(true);
    }

    /** @return whether the server the player is on gets the message too */
    private boolean send(byte[] message) {
        final PluginMessageEvent event = new PluginMessageEvent(player, mock(ServerConnection.class), BuildModListener.CHANNEL, message);
        listener.onMessage(event);
        return event.getResult().isAllowed();
    }

    private boolean send(Object message) {
        return send(BuildModCodec.encode(message));
    }

    @Test
    @DisplayName("a builder's mod is told to show one button, in their language")
    void showsTheButton() {
        makeBuilder();
        when(player.getEffectiveLocale()).thenReturn(Locale.GERMANY);
        assertFalse(send(new Hello(Hello.PROTOCOL)));

        final ArgumentCaptor<byte[]> sent = ArgumentCaptor.forClass(byte[].class);
        verify(player).sendPluginMessage(eq(BuildModListener.CHANNEL), sent.capture());
        assertEquals(new Buttons(List.of(new Buttons.Button(Press.BUILD_SERVER, "minecraft:brush", "Bauserver"))),
                BuildModCodec.decode(sent.getValue()).orElseThrow());
    }

    @Test
    @DisplayName("a mod that is too old is told to update, on the build server too, and only when they may build")
    void asksToUpdate() {
        assertFalse(send(new Hello(0)));
        verify(player, never()).sendPluginMessage(any(), any(byte[].class));

        makeBuilder();
        when(trips.isBuilding(player)).thenReturn(false, true);
        assertFalse(send(new Hello(0)));
        assertFalse(send(new Hello(0)));

        final ArgumentCaptor<byte[]> sent = ArgumentCaptor.forClass(byte[].class);
        verify(player, times(2)).sendPluginMessage(eq(BuildModListener.CHANNEL), sent.capture());
        for (byte[] answer : sent.getAllValues()) {
            final List<Buttons.Button> buttons = ((Buttons) BuildModCodec.decode(answer).orElseThrow()).getButtons();
            assertEquals(List.of("Update the mod"), buttons.stream().map(Buttons.Button::getLabel).toList());
            assertTrue(buttons.getFirst().getLink().endsWith(".jar"));
        }
        verify(trips, never()).leave(any());
    }

    @Test
    @DisplayName("the button does what /server build does")
    void goesToTheBuildServer() {
        makeBuilder();
        assertFalse(send(new Press(Press.BUILD_SERVER)));
        verify(trips).go(player);
    }

    @Test
    @DisplayName("presses in quick succession count once")
    void limitsPresses() {
        makeBuilder();
        for (int i = 0; i < 100; i++) {
            send(new Press(Press.BUILD_SERVER));
        }
        verify(trips, times(1)).go(player);

        clock.addAndGet(Duration.ofSeconds(1).toNanos());
        send(new Press(Press.BUILD_SERVER));
        verify(trips, times(2)).go(player);
    }

    @Test
    @DisplayName("without the permission the mod hears nothing, and a changed one gets nowhere")
    void ignoresOthers() {
        assertFalse(send(new Hello(Hello.PROTOCOL)));
        assertFalse(send(new Press(Press.BUILD_SERVER)));
        verify(player, never()).sendPluginMessage(any(), any(byte[].class));
        verify(trips, never()).go(any());
    }

    @Test
    @DisplayName("on the build server Leave takes anyone back, and that server answers the rest")
    void leavesTheBuildServer() {
        when(trips.isBuilding(player)).thenReturn(true);
        assertTrue(send(new Hello(Hello.PROTOCOL)));
        assertTrue(send(new Press("builds")));
        verify(trips, never()).leave(any());

        assertFalse(send(new Press(Press.LEAVE)));
        verify(trips).leave(player);
    }

    @Test
    @DisplayName("broken messages, other channels and what servers send are left alone")
    void leavesTheRestAlone() {
        makeBuilder();
        assertFalse(send(new byte[]{1, 2, 3}));

        final byte[] press = BuildModCodec.encode(new Press(Press.BUILD_SERVER));
        listener.onMessage(new PluginMessageEvent(player, mock(ChannelMessageSink.class),
                MinecraftChannelIdentifier.from("other:channel"), press));
        listener.onMessage(new PluginMessageEvent(mock(ServerConnection.class), player, BuildModListener.CHANNEL, press));
        verify(trips, never()).go(any());
    }
}
