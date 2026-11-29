package me.mykindos.betterpvp.proxy.network;

import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.slf4j.Logger;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asks Placement which server a player joining the network lands on: their camp, or a Spawn server. */
public class FirstServers {

    private final ProxyBus bus;
    private final Logger logger;

    public FirstServers(ProxyBus bus, Logger logger) {
        this.bus = bus;
        this.logger = logger;
    }

    /** The server's name, or empty when Placement could not be asked or had nowhere. */
    public CompletableFuture<Optional<String>> serverFor(UUID player) {
        return bus.ask(PlacementMessages.JOIN, Map.of(
                        PlacementMessages.PLAYER, player.toString(),
                        PlacementMessages.ASKER, bus.origin()),
                        // Placing a camp can mean allocating a server, which is a round trip to Kubernetes.
                        Duration.ofSeconds(5))
                .thenApply(answer -> {
                    final Optional<String> server = Optional.ofNullable(answer.get(PlacementMessages.SERVER));
                    if (server.isEmpty()) {
                        logger.warn("Placement has nowhere for {}: {}", player, answer.get(PlacementMessages.REASON));
                    }
                    return server;
                })
                .exceptionally(error -> {
                    logger.warn("Could not ask Placement where {} goes", player, error);
                    return Optional.empty();
                });
    }
}
