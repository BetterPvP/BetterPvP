package me.mykindos.betterpvp.proxy.network;

import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.slf4j.Logger;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Asks Placement which server a player joining the network lands on: their camp, or a Spawn server. */
public class FirstServers {

    /** Placement holds a slot for each ask it answers with a server, so a server this proxy lacks is asked for less often. */
    private static final int CHECKS_PER_ASK = 4;

    private final ProxyBus bus;
    private final Logger logger;
    private final Duration retry;
    private final Duration limit;

    public FirstServers(ProxyBus bus, Logger logger) {
        this(bus, logger, Duration.ofMillis(PlacementMessages.STARTING_RETRY_MILLIS),
                Duration.ofSeconds(PlacementMessages.STARTING_LIMIT_SECONDS));
    }

    FirstServers(ProxyBus bus, Logger logger, Duration retry, Duration limit) {
        this.bus = bus;
        this.logger = logger;
        this.retry = retry;
        this.limit = limit;
    }

    /** Asks once. The server's name, or empty when Placement could not be asked or had nowhere. */
    public CompletableFuture<Optional<String>> serverFor(UUID player) {
        return ask(player).thenApply(answer -> Optional.ofNullable(answer.get(PlacementMessages.SERVER)));
    }

    /**
     * Like {@link #serverFor(UUID)}, but asks again until the server is up when Placement is starting one, and until
     * this proxy knows the server, since it can learn of a new one a moment after Placement does.
     *
     * @param known whether this proxy can send the player to the server
     * @param waits called before each further ask, and answers whether the player is still there to wait
     */
    public CompletableFuture<Optional<String>> awaitServerFor(UUID player, Predicate<String> known, BooleanSupplier waits) {
        return awaitServerFor(player, known, waits, false, System.nanoTime() + limit.toNanos());
    }

    /** @param wasStarting whether an earlier answer said so, which one lost answer since doesn't undo */
    private CompletableFuture<Optional<String>> awaitServerFor(UUID player, Predicate<String> known, BooleanSupplier waits,
                                                               boolean wasStarting, long deadline) {
        return ask(player).thenCompose(answer -> {
            final Optional<String> server = Optional.ofNullable(answer.get(PlacementMessages.SERVER));
            final boolean starting = answer.isEmpty() ? wasStarting : answer.containsKey(PlacementMessages.STARTING);
            if (server.isPresent()) {
                return awaitKnown(server.get(), known, System.nanoTime() + retry.multipliedBy(CHECKS_PER_ASK).toNanos())
                        .thenCompose(found -> found || System.nanoTime() - deadline >= 0 || !waits.getAsBoolean()
                                ? CompletableFuture.completedFuture(server)
                                : awaitServerFor(player, known, waits, true, deadline));
            }
            if (!starting || System.nanoTime() - deadline >= 0 || !waits.getAsBoolean()) {
                return CompletableFuture.completedFuture(server);
            }
            return later(() -> awaitServerFor(player, known, waits, true, deadline));
        });
    }

    /** Whether this proxy learns of the server in time. */
    private CompletableFuture<Boolean> awaitKnown(String server, Predicate<String> known, long deadline) {
        if (known.test(server)) {
            return CompletableFuture.completedFuture(true);
        }
        if (System.nanoTime() - deadline >= 0) {
            return CompletableFuture.completedFuture(false);
        }
        return later(() -> awaitKnown(server, known, deadline));
    }

    private <T> CompletableFuture<T> later(Supplier<CompletableFuture<T>> next) {
        return CompletableFuture.supplyAsync(next, CompletableFuture.delayedExecutor(retry.toMillis(), TimeUnit.MILLISECONDS))
                .thenCompose(Function.identity());
    }

    /** Placement's answer, or an empty one when it could not be asked. */
    private CompletableFuture<Map<String, String>> ask(UUID player) {
        return bus.ask(PlacementMessages.JOIN, Map.of(
                        PlacementMessages.PLAYER, player.toString(),
                        PlacementMessages.ASKER, bus.origin()),
                        // Placing a camp can mean allocating a server, which is a round trip to Kubernetes.
                        Duration.ofSeconds(5))
                .whenComplete((answer, error) -> {
                    if (error != null) {
                        logger.warn("Could not ask Placement where {} goes", player, error);
                    } else if (!answer.containsKey(PlacementMessages.SERVER) && !answer.containsKey(PlacementMessages.STARTING)) {
                        logger.warn("Placement has nowhere for {}: {}", player, answer.get(PlacementMessages.REASON));
                    }
                })
                .exceptionally(error -> Map.of());
    }
}
