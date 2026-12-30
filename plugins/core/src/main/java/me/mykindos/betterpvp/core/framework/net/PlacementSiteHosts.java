package me.mykindos.betterpvp.core.framework.net;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Hosts decided by the Placement service, asked over the {@link MessageBus} in the format of
 * {@link PlacementMessages}.
 * <p>
 * No answer, or an answer naming no server, is empty. That happens when NATS or Placement cannot be reached, and
 * nothing is moved while it lasts.
 */
@CustomLog
public class PlacementSiteHosts implements SiteHosts {

    private final MessageBus bus;
    private final Duration retry;
    private final Duration limit;

    public PlacementSiteHosts(@NotNull MessageBus bus) {
        this(bus, Duration.ofMillis(PlacementMessages.STARTING_RETRY_MILLIS),
                Duration.ofSeconds(PlacementMessages.STARTING_LIMIT_SECONDS));
    }

    PlacementSiteHosts(@NotNull MessageBus bus, @NotNull Duration retry, @NotNull Duration limit) {
        this.bus = bus;
        this.retry = retry;
        this.limit = limit;
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> hostFor(@NotNull String siteId, long ownerId, boolean owned,
                                                                @NotNull String asker) {
        // Allocating a new server is a round trip to Kubernetes, so this waits longer than a chat lookup would.
        return bus.ask(place(siteId, ownerId, owned, asker), Duration.ofSeconds(5))
                .thenApply(reply -> named("site " + siteId + " of owner " + ownerId, reply));
    }

    /** While Placement is starting a server for the site, it is asked again until that server is up. */
    @Override
    public @NotNull CompletableFuture<Optional<String>> awaitHostFor(@NotNull String siteId, long ownerId, boolean owned,
                                                                     @NotNull String asker) {
        return askUntilStarted(place(siteId, ownerId, owned, asker), false, System.nanoTime() + limit.toNanos())
                .thenApply(reply -> named("site " + siteId + " of owner " + ownerId, reply));
    }

    private @NotNull BusMessage place(@NotNull String siteId, long ownerId, boolean owned, @NotNull String asker) {
        return BusMessage.of(PlacementMessages.PLACE, Map.of(
                PlacementMessages.SITE, siteId,
                PlacementMessages.OWNER, String.valueOf(ownerId),
                PlacementMessages.OWNED, String.valueOf(owned),
                PlacementMessages.ASKER, asker));
    }

    /** A lost ask costs only the head start, since {@link #awaitHostFor} starts a server too. */
    @Override
    public void prepare(@NotNull String siteId) {
        bus.ask(BusMessage.of(PlacementMessages.PREPARE, Map.of(PlacementMessages.SITE, siteId)), Duration.ofSeconds(5));
    }

    @Override
    public @NotNull CompletableFuture<Void> release(@NotNull String siteId, long ownerId, @NotNull String server) {
        final BusMessage ask = BusMessage.of(PlacementMessages.RELEASE, Map.of(
                PlacementMessages.SITE, siteId,
                PlacementMessages.OWNER, String.valueOf(ownerId),
                PlacementMessages.SERVER, server));

        return bus.ask(ask, Duration.ofSeconds(5)).thenAccept(reply -> {
            if (reply.isEmpty()) {
                // The lease still lapses a minute after this server stops advertising the site.
                log.warn("Placement did not confirm releasing site {} of owner {}", siteId, ownerId).submit();
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> hostForRole(@NotNull String role, @NotNull String asker) {
        final BusMessage ask = BusMessage.of(PlacementMessages.PLACE_ROLE, Map.of(
                PlacementMessages.ROLE, role,
                PlacementMessages.ASKER, asker));

        return bus.ask(ask, Duration.ofSeconds(5)).thenApply(reply -> named("a " + role + " server", reply));
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> homeFor(@NotNull UUID player, @NotNull String asker) {
        final BusMessage ask = BusMessage.of(PlacementMessages.JOIN, Map.of(
                PlacementMessages.PLAYER, player.toString(),
                PlacementMessages.ASKER, asker));

        return bus.ask(ask, Duration.ofSeconds(5)).thenApply(reply -> named("the home of " + player, reply));
    }

    @Override
    public @NotNull CompletableFuture<Boolean> allocate(@NotNull String server) {
        final BusMessage ask = BusMessage.of(PlacementMessages.ALLOCATE, Map.of(
                PlacementMessages.SERVER, server,
                PlacementMessages.ASKER, Core.getCurrentRealm().getServer().getName()));

        return bus.ask(ask, Duration.ofSeconds(5)).thenApply(answered -> {
            if (answered.isEmpty()) {
                log.warn("Placement did not answer when allocating {}", server).submit();
                return false;
            }
            final boolean allocated = answered.get().get(PlacementMessages.SERVER).isPresent();
            if (!allocated) {
                log.warn("Placement could not allocate {}: {}", server,
                        answered.get().getOrDefault(PlacementMessages.REASON, "no reason given")).submit();
            }
            return allocated;
        });
    }

    /** @param wasStarting whether an earlier answer said so, which one lost answer since doesn't undo */
    private @NotNull CompletableFuture<Optional<BusMessage>> askUntilStarted(@NotNull BusMessage ask, boolean wasStarting,
                                                                             long deadline) {
        return bus.ask(ask, Duration.ofSeconds(5)).thenCompose(answered -> {
            final boolean starting = answered.map(reply -> reply.get(PlacementMessages.STARTING).isPresent()).orElse(wasStarting);
            if (!starting || System.nanoTime() - deadline >= 0) {
                return CompletableFuture.completedFuture(answered);
            }
            return CompletableFuture.supplyAsync(() -> askUntilStarted(ask, true, deadline),
                    CompletableFuture.delayedExecutor(retry.toMillis(), TimeUnit.MILLISECONDS))
                    .thenCompose(Function.identity());
        });
    }

    private @NotNull Optional<String> named(@NotNull String wanted, @NotNull Optional<BusMessage> answered) {
        if (answered.isEmpty()) {
            log.warn("Placement did not answer for {}", wanted).submit();
            return Optional.empty();
        }

        final BusMessage reply = answered.get();
        final Optional<String> server = reply.get(PlacementMessages.SERVER);
        if (server.isEmpty()) {
            log.warn("Placement could not place {}: {}", wanted,
                    reply.getOrDefault(PlacementMessages.REASON, "no reason given")).submit();
        }
        return server;
    }
}
