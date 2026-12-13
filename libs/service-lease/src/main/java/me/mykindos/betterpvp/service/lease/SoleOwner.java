package me.mykindos.betterpvp.service.lease;

import io.nats.client.Dispatcher;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Keeps a service's {@link OwnerLease} and says whether this instance may answer. It takes the lease when it can,
 * renews it every quarter of its TTL, and stops answering once its last renewal is two thirds of a TTL old, because by
 * the time the key expires another instance may hold it. An owner that finds another instance holding the key stops
 * for good, since that instance may have decided things this one never heard of.
 * <p>
 * Given subjects to {@link #answerOn answer on}, it subscribes to them while it serves and unsubscribes once deposed.
 */
public class SoleOwner implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(SoleOwner.class.getName());

    private final OwnerLease lease;
    private final ScheduledExecutorService timer;
    private final Runnable onServe;
    private final Runnable onDeposed;
    private final LongSupplier nanos;
    private volatile boolean serving;
    private volatile long renewedAt;
    private boolean deposed;
    private boolean closed;
    private ScheduledFuture<?> ticking;
    private volatile Dispatcher dispatcher;
    private volatile String queue;
    private volatile List<String> subjects = List.of();

    /**
     * @param onServe   runs once this instance holds the lease, before it subscribes to what it answers on
     * @param onDeposed runs once, when another instance holds the lease, after it has unsubscribed
     */
    public SoleOwner(@NotNull OwnerLease lease, @NotNull ScheduledExecutorService timer, @NotNull Runnable onServe,
                     @NotNull Runnable onDeposed) {
        this(lease, timer, onServe, onDeposed, System::nanoTime);
    }

    /** @param nanos the clock the lease's age is measured on, which a test moves itself */
    public SoleOwner(@NotNull OwnerLease lease, @NotNull ScheduledExecutorService timer, @NotNull Runnable onServe,
              @NotNull Runnable onDeposed, @NotNull LongSupplier nanos) {
        this.lease = lease;
        this.timer = timer;
        this.onServe = onServe;
        this.onDeposed = onDeposed;
        this.nanos = nanos;
    }

    /** Takes the lease at once if it can, and keeps trying to take or renew it after. */
    public void start() {
        keep();
        final long period = Math.max(100, lease.ttl().toMillis() / 4);
        ticking = timer.scheduleAtFixedRate(this::keep, period, period, TimeUnit.MILLISECONDS);
    }

    /**
     * Subscribes {@code subjects} on {@code dispatcher}, in the queue group {@code queue}, whenever this instance
     * serves, and unsubscribes them when it is deposed. Call it before {@link #start}.
     */
    public void answerOn(@NotNull Dispatcher dispatcher, @NotNull String queue, @NotNull List<String> subjects) {
        this.dispatcher = dispatcher;
        this.queue = queue;
        this.subjects = List.copyOf(subjects);
    }

    /**
     * Whether a request that just arrived may be answered. One that finds a held lease stale is dropped, and the lease
     * is renewed on the timer rather than on the request's thread, so the next request finds it fresh.
     */
    public boolean admit() {
        if (answering()) {
            return true;
        }
        if (serving) {
            timer.execute(this::keep);
        }
        return false;
    }

    public boolean isServing() {
        return serving;
    }

    /** Whether this instance holds a lease recent enough that no other instance can have taken it. */
    public boolean answering() {
        return serving && nanos.getAsLong() - renewedAt <= lease.ttl().toNanos() * 2 / 3;
    }

    /**
     * Takes, renews or gives up the lease. Runs on the timer, and once more for a request that finds it stale.
     * {@code onDeposed} runs after the lock is let go, because it may exit the process, and the shutdown hook closes
     * this owner, which needs the lock.
     */
    public void keep() {
        if (keepLocked()) {
            final Dispatcher answering = dispatcher;
            if (answering != null) {
                subjects.forEach(answering::unsubscribe);
            }
            onDeposed.run();
        }
    }

    /** @return whether this call found another instance holding the lease */
    private synchronized boolean keepLocked() {
        if (deposed || closed) {
            return false;
        }
        final long now = nanos.getAsLong();
        try {
            if (!serving) {
                if (lease.acquire()) {
                    renewedAt = now;
                    serving = true;
                    LOG.log(System.Logger.Level.INFO, "Instance " + lease.instance() + " holds the owner lease");
                    onServe.run();
                    final Dispatcher answering = dispatcher;
                    if (answering != null) {
                        subjects.forEach(subject -> answering.subscribe(subject, queue));
                    }
                }
            } else if (lease.renew()) {
                renewedAt = now;
            } else {
                serving = false;
                deposed = true;
                LOG.log(System.Logger.Level.ERROR, "Instance " + lease.instance() + " lost the owner lease to another");
                return true;
            }
        } catch (IOException exception) {
            // NATS is out of reach, and so is every request, so this instance keeps what it knows for when it comes back
            LOG.log(System.Logger.Level.WARNING, "Could not reach the owner lease", exception);
        }
        return false;
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (ticking != null) {
            ticking.cancel(false);
        }
        if (serving) {
            serving = false;
            try {
                lease.release();
            } catch (IOException exception) {
                LOG.log(System.Logger.Level.WARNING,
                        "Could not hand back the owner lease, so the next instance waits out its TTL", exception);
            }
        }
    }
}
