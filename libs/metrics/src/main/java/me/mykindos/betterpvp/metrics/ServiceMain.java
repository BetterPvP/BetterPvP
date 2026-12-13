package me.mykindos.betterpvp.metrics;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import java.util.function.Function;

/** What every standalone service's {@code main} does: reads its settings and runs until the JVM is asked to stop. */
public final class ServiceMain {

    private static final System.Logger LOG = System.getLogger(ServiceMain.class.getName());

    private ServiceMain() {
    }

    /** The value of {@code key} in {@code settings}, or {@code fallback} when it is unset or blank. */
    public static @NotNull String setting(@NotNull Function<String, String> settings, @NotNull String key,
                                          @NotNull String fallback) {
        final String value = settings.apply(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Blocks until the JVM shuts down, closing {@code running} on the way out. */
    public static void runUntilStopped(@NotNull String service, @NotNull AutoCloseable running)
            throws InterruptedException {
        runUntilStopped(service, running, Runtime.getRuntime()::addShutdownHook);
    }

    /** @param hooks takes the thread to run at shutdown, which a test starts itself */
    static void runUntilStopped(@NotNull String service, @NotNull AutoCloseable running,
                                @NotNull Consumer<Thread> hooks) throws InterruptedException {
        final CountDownLatch stopped = new CountDownLatch(1);
        hooks.accept(new Thread(() -> stop(service, running, stopped), service + "-shutdown"));
        stopped.await();
    }

    private static void stop(@NotNull String service, @NotNull AutoCloseable running, @NotNull CountDownLatch stopped) {
        try {
            running.close();
        } catch (Exception exception) {
            LOG.log(System.Logger.Level.WARNING, service + " did not close cleanly", exception);
        } finally {
            stopped.countDown();
        }
    }
}
