package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.network.HandshakeIntent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A player arriving on a proxy")
class TransferArrivalsTest {

    private final TransferArrivals arrivals = new TransferArrivals();

    private static Player player(HandshakeIntent intent) {
        final Player player = mock(Player.class);
        when(player.getHandshakeIntent()).thenReturn(intent);
        return player;
    }

    @Test
    @DisplayName("is told they were moved after an update, once on their first server, when a closing proxy sent them")
    void welcomesTransferredPlayers() {
        final Player player = player(HandshakeIntent.TRANSFER);
        arrivals.onServerPostConnect(new ServerPostConnectEvent(player, null));

        verify(player).sendMessage(argThat((Component message) -> message instanceof TranslatableComponent translatable
                && translatable.key().equals("proxy.network.moved")));
    }

    @Test
    @DisplayName("hears nothing when they joined normally")
    void quietOnNormalJoin() {
        final Player player = player(HandshakeIntent.LOGIN);
        arrivals.onServerPostConnect(new ServerPostConnectEvent(player, null));

        verify(player, never()).sendMessage(any(Component.class));
    }

    @Test
    @DisplayName("hears nothing again when they later switch servers")
    void quietOnServerSwitch() {
        final Player player = player(HandshakeIntent.TRANSFER);
        arrivals.onServerPostConnect(new ServerPostConnectEvent(player, mock(RegisteredServer.class)));

        verify(player, never()).sendMessage(any(Component.class));
    }
}
