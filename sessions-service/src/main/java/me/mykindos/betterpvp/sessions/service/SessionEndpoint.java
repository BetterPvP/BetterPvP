package me.mykindos.betterpvp.sessions.service;

import me.mykindos.betterpvp.service.lease.OwnerLease;
import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.Subjects;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Takes session requests off NATS and answers them on each request's reply subject.
 * <p>
 * A claim on a player another server owns is retried until that lease is released or expires, or the claim's wait
 * runs out, and only then answered.
 * <p>
 * Leases live in this instance's memory, so only the instance holding the {@link OwnerLease} answers, and any other
 * one waits until it can take that lease. An owner that has not renewed the lease for two thirds of its TTL drops
 * requests until it renews again, because by the time the key expires another instance may hold it. An owner that
 * finds another instance holding the key stops answering for good, since that instance may have granted players.
 */
public class SessionEndpoint implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(SessionEndpoint.class.getName());
    private static final String ORIGIN = "sessions";
    private static final List<String> TOPICS = List.of(SessionProtocol.CLAIM, SessionProtocol.RELEASE,
            SessionProtocol.HEARTBEAT, SessionProtocol.LOGIN, SessionProtocol.LOGOUT, SessionProtocol.PROXY_HEARTBEAT,
            SessionProtocol.CONNECTED, SessionProtocol.ONLINE);

    private final Connection connection;
    private final String prefix;
    private final LeaseBook book;
    private final ScheduledExecutorService workers;
    private final long maxWaitMillis;
    private final OwnerLease owner;
    private final Runnable onDeposed;
    private final LongSupplier nanos;
    private final EnvelopeCodec codec = new EnvelopeCodec();
    private Dispatcher dispatcher;
    private ScheduledFuture<?> ownership;
    private volatile boolean serving;
    private volatile long renewedAt;
    private boolean deposed;
    private boolean closed;

    /** @param onDeposed runs once, when this instance stops answering because it lost the lease */
    public SessionEndpoint(@NotNull Connection connection, @NotNull String prefix, @NotNull LeaseBook book,
                           @NotNull ScheduledExecutorService workers, long maxWaitMillis, @NotNull OwnerLease owner,
                           @NotNull Runnable onDeposed) {
        this(connection, prefix, book, workers, maxWaitMillis, owner, onDeposed, System::nanoTime);
    }

    /** @param nanos the clock the lease's age is measured on */
    SessionEndpoint(@NotNull Connection connection, @NotNull String prefix, @NotNull LeaseBook book,
                    @NotNull ScheduledExecutorService workers, long maxWaitMillis, @NotNull OwnerLease owner,
                    @NotNull Runnable onDeposed, @NotNull LongSupplier nanos) {
        this.nanos = nanos;
        this.connection = connection;
        this.prefix = prefix;
        this.book = book;
        this.workers = workers;
        this.maxWaitMillis = maxWaitMillis;
        this.owner = owner;
        this.onDeposed = onDeposed;
    }

    /** Answers at once if this instance can take the lease, and keeps trying to take it otherwise. */
    public void start() {
        dispatcher = connection.createDispatcher(message -> workers.execute(() -> handle(message)));
        keepOwnership();
        final long period = Math.max(100, owner.ttl().toMillis() / 4);
        ownership = workers.scheduleAtFixedRate(this::keepOwnership, period, period, TimeUnit.MILLISECONDS);
    }

    public boolean isServing() {
        return serving;
    }

    /** Whether this instance holds a lease recent enough that no other instance can have taken it. */
    boolean answering() {
        return serving && nanos.getAsLong() - renewedAt <= owner.ttl().toNanos() * 2 / 3;
    }

    /** Takes, renews or gives up the lease. Runs on a timer every quarter of its TTL. */
    synchronized void keepOwnership() {
        if (deposed || closed) {
            return;
        }
        final long now = nanos.getAsLong();
        try {
            if (!serving) {
                if (owner.acquire()) {
                    renewedAt = now;
                    serve();
                }
            } else if (owner.renew()) {
                renewedAt = now;
            } else {
                depose("another instance holds the lease");
            }
        } catch (IOException exception) {
            // NATS is out of reach, and so is every request, so this instance keeps its book for when it comes back
            LOG.log(System.Logger.Level.WARNING, "Could not reach the owner lease", exception);
        }
    }

    private void serve() {
        if (owner.followsEarlierOwner()) {
            book.takeOver();
        }
        for (String topic : TOPICS) {
            dispatcher.subscribe(Subjects.bus(prefix, topic), ORIGIN);
        }
        serving = true;
        LOG.log(System.Logger.Level.INFO, "Instance " + owner.instance() + " holds the sessions lease and is answering");
    }

    private void depose(@NotNull String reason) {
        serving = false;
        deposed = true;
        for (String topic : TOPICS) {
            dispatcher.unsubscribe(Subjects.bus(prefix, topic));
        }
        LOG.log(System.Logger.Level.ERROR, "Instance " + owner.instance() + " stopped answering, " + reason);
        onDeposed.run();
    }

    private void handle(@NotNull Message message) {
        if (!answering()) {
            if (serving) {
                // The first requests after an outage find the lease stale, so renew it now rather than on the timer
                workers.execute(this::keepOwnership);
            }
            return;
        }
        final NetworkEnvelope request;
        try {
            request = codec.decode(message.getData());
        } catch (IOException exception) {
            LOG.log(System.Logger.Level.WARNING, "Dropped an unreadable request on " + message.getSubject(), exception);
            return;
        }

        final Map<String, String> payload = request.getPayload();
        try {
            switch (request.getTopic()) {
                case SessionProtocol.CLAIM -> {
                    final long wait = Math.min(maxWaitMillis, Long.parseLong(payload.getOrDefault(SessionProtocol.WAIT, "0")));
                    claim(message, request, System.currentTimeMillis() + wait, 0);
                }
                case SessionProtocol.RELEASE -> {
                    final boolean released = book.release(player(payload), payload.get(SessionProtocol.SERVER),
                            Long.parseLong(payload.get(SessionProtocol.EPOCH)));
                    reply(message, request, Map.of(SessionProtocol.RESULT,
                            released ? SessionProtocol.RELEASED : SessionProtocol.STALE));
                }
                case SessionProtocol.HEARTBEAT -> book.heartbeat(payload.get(SessionProtocol.SERVER),
                        SessionProtocol.decodeLeases(payload.getOrDefault(SessionProtocol.LEASES, "")));
                case SessionProtocol.LOGIN -> {
                    final boolean accepted = book.login(player(payload),
                            payload.getOrDefault(SessionProtocol.NAME, payload.get(SessionProtocol.PLAYER)),
                            payload.get(SessionProtocol.PROXY));
                    reply(message, request, Map.of(SessionProtocol.RESULT,
                            accepted ? SessionProtocol.ACCEPTED : SessionProtocol.REFUSED));
                }
                case SessionProtocol.LOGOUT -> {
                    book.logout(player(payload), payload.get(SessionProtocol.PROXY));
                    reply(message, request, Map.of(SessionProtocol.RESULT, SessionProtocol.RELEASED));
                }
                case SessionProtocol.PROXY_HEARTBEAT -> book.proxyHeartbeat(payload.get(SessionProtocol.PROXY),
                        PlayerWhereabouts.decode(payload.getOrDefault(SessionProtocol.PLAYERS, "")));
                case SessionProtocol.CONNECTED -> book.connected(player(payload), payload.get(SessionProtocol.PROXY),
                        payload.get(SessionProtocol.SERVER));
                case SessionProtocol.ONLINE -> reply(message, request,
                        Map.of(SessionProtocol.PLAYERS, PlayerWhereabouts.encode(book.online())));
                default -> LOG.log(System.Logger.Level.WARNING, "Ignored a request on unknown topic " + request.getTopic());
            }
        } catch (RuntimeException exception) {
            LOG.log(System.Logger.Level.WARNING, "Dropped a malformed " + request.getTopic() + " request", exception);
        }
    }

    private void claim(@NotNull Message message, @NotNull NetworkEnvelope request, long deadline, int attempt) {
        if (!answering()) {
            // Another instance may own this player by now, so this book must not answer
            return;
        }
        final Map<String, String> payload = request.getPayload();
        final Claim claim = book.claim(player(payload), payload.get(SessionProtocol.SERVER));
        if (claim.isGranted()) {
            reply(message, request, Map.of(SessionProtocol.RESULT, SessionProtocol.GRANTED,
                    SessionProtocol.EPOCH, String.valueOf(claim.getEpoch())));
        } else if (System.currentTimeMillis() >= deadline) {
            reply(message, request, claim.getHolder() == null
                    ? Map.of(SessionProtocol.RESULT, SessionProtocol.HELD)
                    : Map.of(SessionProtocol.RESULT, SessionProtocol.HELD, SessionProtocol.HOLDER, claim.getHolder()));
        } else {
            // Asked again every second, in case the holder missed it. An unknown holder is waited for, not asked.
            if (attempt % 10 == 0 && claim.getHolder() != null) {
                tell(SessionProtocol.WANTED, Map.of(SessionProtocol.PLAYER, payload.get(SessionProtocol.PLAYER),
                        SessionProtocol.HOLDER, claim.getHolder(),
                        SessionProtocol.SERVER, payload.get(SessionProtocol.SERVER)));
            }
            workers.schedule(() -> claim(message, request, deadline, attempt + 1), 100, TimeUnit.MILLISECONDS);
        }
    }

    private void tell(@NotNull String topic, @NotNull Map<String, String> payload) {
        connection.publish(Subjects.bus(prefix, topic), codec.encode(new NetworkEnvelope(topic, ORIGIN, null, false, payload)));
    }

    private void reply(@NotNull Message message, @NotNull NetworkEnvelope request, @NotNull Map<String, String> answer) {
        if (message.getReplyTo() == null) {
            return;
        }
        connection.publish(message.getReplyTo(),
                codec.encode(new NetworkEnvelope(request.getTopic(), ORIGIN, request.getCorrelationId(), true, answer)));
    }

    private static UUID player(@NotNull Map<String, String> payload) {
        return UUID.fromString(payload.get(SessionProtocol.PLAYER));
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (ownership != null) {
            ownership.cancel(false);
        }
        if (dispatcher != null) {
            connection.closeDispatcher(dispatcher);
        }
        if (serving) {
            serving = false;
            try {
                owner.release();
            } catch (IOException exception) {
                LOG.log(System.Logger.Level.WARNING,
                        "Could not hand back the owner lease, so the next instance waits out its TTL", exception);
            }
        }
        workers.shutdown();
    }
}
