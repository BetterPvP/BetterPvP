package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import me.mykindos.betterpvp.network.protocol.BuildMessages;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.proxy.network.ProxyBus;
import org.slf4j.Logger;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The server builders work on. Its fleet sits at zero, so Placement starts one the first time it is asked for, and
 * answers with it once it has booted.
 */
public class BuildServer {

    static final Duration RETRY = Duration.ofSeconds(5);
    static final int ATTEMPTS = 48;

    private final Object plugin;
    private final ProxyServer proxy;
    private final ProxyBus bus;
    private final Logger logger;

    public BuildServer(Object plugin, ProxyServer proxy, ProxyBus bus, Logger logger) {
        this.plugin = plugin;
        this.proxy = proxy;
        this.bus = bus;
        this.logger = logger;
    }

    /**
     * Completes with the running build server, starting it when it is off, or with empty when it has not come up after
     * four minutes. Cancelling the future stops asking.
     *
     * @param onStarting runs once when the server is not up yet
     */
    public CompletableFuture<Optional<RegisteredServer>> open(Runnable onStarting) {
        final CompletableFuture<Optional<RegisteredServer>> opened = new CompletableFuture<>();
        attempt(opened, onStarting, 1);
        return opened;
    }

    private void attempt(CompletableFuture<Optional<RegisteredServer>> opened, Runnable onStarting, int attempt) {
        if (opened.isDone()) {
            return;
        }
        find().thenAccept(server -> {
            if (server.isPresent()) {
                opened.complete(server);
                return;
            }
            if (attempt == 1) {
                onStarting.run();
            }
            if (attempt == ATTEMPTS) {
                logger.warn("The build server did not start in time");
                opened.complete(Optional.empty());
                return;
            }
            proxy.getScheduler().buildTask(plugin, () -> attempt(opened, onStarting, attempt + 1)).delay(RETRY).schedule();
        });
    }

    private CompletableFuture<Optional<RegisteredServer>> find() {
        return bus.ask(PlacementMessages.PLACE_ROLE, Map.of(
                        PlacementMessages.ROLE, BuildMessages.ROLE,
                        PlacementMessages.ASKER, bus.origin()), Duration.ofSeconds(5))
                // This proxy can learn of a new server a moment after Placement does.
                .thenApply(answer -> Optional.ofNullable(answer.get(PlacementMessages.SERVER)).flatMap(proxy::getServer))
                .exceptionally(error -> {
                    logger.warn("Could not ask Placement for the build server", error);
                    return Optional.empty();
                });
    }
}
