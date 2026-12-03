package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import me.mykindos.betterpvp.network.protocol.TransferMessages;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Sends a player on when a server asks with {@link TransferMessages#TRANSFER}, if they are on this proxy. */
public class TransferRequests {

    private final ProxyServer proxy;
    private final Logger logger;

    public TransferRequests(ProxyServer proxy, Logger logger) {
        this.proxy = proxy;
        this.logger = logger;
    }

    public void listen(ProxyBus bus) {
        bus.subscribe(TransferMessages.TRANSFER, (topic, payload) -> transfer(payload));
    }

    void transfer(Map<String, String> payload) {
        final UUID uuid;
        try {
            uuid = UUID.fromString(payload.getOrDefault(TransferMessages.PLAYER, ""));
        } catch (IllegalArgumentException malformed) {
            logger.warn("Ignoring a transfer for a malformed player id {}", payload.get(TransferMessages.PLAYER));
            return;
        }
        final Optional<Player> player = proxy.getPlayer(uuid);
        if (player.isEmpty()) {
            return;
        }
        final String name = payload.getOrDefault(TransferMessages.SERVER, "");
        final Optional<RegisteredServer> server = proxy.getServer(name);
        if (server.isEmpty()) {
            logger.warn("Cannot send {} to {}, this proxy does not know that server", player.get().getUsername(), name);
            return;
        }
        player.get().createConnectionRequest(server.get()).fireAndForget();
    }
}
