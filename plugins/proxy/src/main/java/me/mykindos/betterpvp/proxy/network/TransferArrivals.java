package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.network.HandshakeIntent;
import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Tells players who arrived by transfer packet why they saw a loading screen. The network only transfers players off
 * a proxy that is closing for an update (see {@link ProxyDrain}), so a transferred arrival is one of those.
 * <p>
 * The message waits until the player is on their first server, since chat sent while they are still logging in is lost.
 */
public class TransferArrivals {

    @Subscribe
    public void onServerPostConnect(ServerPostConnectEvent event) {
        final Player player = event.getPlayer();
        if (event.getPreviousServer() == null && player.getHandshakeIntent() == HandshakeIntent.TRANSFER) {
            player.sendMessage(Component.translatable("proxy.network.moved", NamedTextColor.GREEN));
        }
    }
}
