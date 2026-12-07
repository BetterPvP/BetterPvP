package me.mykindos.betterpvp.core.logging;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/**
 * The logs submitted while it is open, so a test can check the console lines it caused.
 * <p>
 * {@link LoggerFactory} hands logs to its appenders on its own thread, in the order they were submitted. Reading
 * submits a marker and waits for it, so every log submitted before the read has arrived.
 */
public final class SubmittedLogs implements LogAppender, AutoCloseable {

    private final List<PendingLog> logs = new CopyOnWriteArrayList<>();

    private SubmittedLogs() {
    }

    /** Starts collecting. Logs still queued from before are passed over. */
    public static @NotNull SubmittedLogs capture() {
        final SubmittedLogs captured = new SubmittedLogs();
        LoggerFactory.getInstance().addAppender(captured);
        captured.drain();
        captured.logs.clear();
        return captured;
    }

    /** Every log submitted since {@link #capture()} whose message starts with {@code prefix}. */
    public @NotNull List<PendingLog> startingWith(@NotNull String prefix) {
        drain();
        return logs.stream().filter(log -> log.getMessage() != null && log.getMessage().startsWith(prefix)).toList();
    }

    @Override
    public void append(PendingLog log) {
        logs.add(log);
    }

    @Override
    public void close() {
        LoggerFactory.getInstance().removeAppender(this);
    }

    private void drain() {
        final PendingLog marker = new PendingLog(-1, SubmittedLogs.class.getSimpleName(), "TRACE", "marker",
                System.currentTimeMillis(), new Object[0]);
        marker.submit();
        final long deadline = System.currentTimeMillis() + 10_000;
        while (logs.stream().noneMatch(log -> log == marker)) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("The logger handed nothing over for 10 seconds");
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(5));
        }
        logs.removeIf(log -> log == marker);
    }
}
