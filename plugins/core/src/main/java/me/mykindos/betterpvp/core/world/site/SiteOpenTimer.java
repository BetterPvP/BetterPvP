package me.mykindos.betterpvp.core.world.site;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetrics;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Times each instance open in three stages: the owner's prepare, building the world, and the world-load listeners that
 * install its content. Each finished open is logged and recorded in the {@code bpvp.site.open} timer, tagged with the
 * site and the stage, once metrics are being served.
 * <p>
 * Content is installed while the world is being built, in its load event, so building is what is left of the time
 * after preparing once the load event's own time is taken out.
 */
@CustomLog
@Singleton
public class SiteOpenTimer {

    private final Supplier<@Nullable MeterRegistry> registry;
    private final LongSupplier clock;
    private final Map<String, Open> opening = new ConcurrentHashMap<>();

    @Inject
    SiteOpenTimer(@NotNull ServerMetrics metrics) {
        this(metrics::getRegistry, System::nanoTime);
    }

    SiteOpenTimer(@NotNull Supplier<@Nullable MeterRegistry> registry, @NotNull LongSupplier clock) {
        this.registry = registry;
        this.clock = clock;
    }

    /** Starts timing the open of {@code worldName} for {@code key}. */
    @NotNull Open begin(@NotNull SiteKey key, @NotNull String worldName) {
        final Open open = new Open(key, worldName, clock.getAsLong());
        opening.put(worldName, open);
        return open;
    }

    /** The load event of a world began. Only a world being opened as an instance is timed. */
    void loadStarted(@NotNull String worldName) {
        final Open open = opening.get(worldName);
        if (open != null) {
            open.loadStarted = clock.getAsLong();
        }
    }

    /** Every listener of a world's load event has run. */
    void loadFinished(@NotNull String worldName) {
        final Open open = opening.get(worldName);
        if (open != null && open.loadStarted >= 0) {
            open.content += clock.getAsLong() - open.loadStarted;
            open.loadStarted = -1;
        }
    }

    private void record(@NotNull Open open, long prepare, long world) {
        log.info("Opened {} at world '{}' in {} ms: prepare {} ms, world {} ms, content {} ms", open.key,
                open.worldName, millis(prepare + world + open.content), millis(prepare), millis(world),
                millis(open.content)).submit();

        final MeterRegistry meters = registry.get();
        if (meters == null) {
            return;
        }
        stage(meters, open.key, "prepare").record(prepare, TimeUnit.NANOSECONDS);
        stage(meters, open.key, "world").record(world, TimeUnit.NANOSECONDS);
        stage(meters, open.key, "content").record(open.content, TimeUnit.NANOSECONDS);
    }

    private static @NotNull Timer stage(@NotNull MeterRegistry meters, @NotNull SiteKey key, @NotNull String stage) {
        return Timer.builder("bpvp.site.open")
                .description("Time to open a site instance, by stage")
                .tags("site", key.getSiteId(), "stage", stage)
                .publishPercentileHistogram()
                .maximumExpectedValue(Duration.ofSeconds(30))
                .register(meters);
    }

    private static long millis(long nanos) {
        return TimeUnit.NANOSECONDS.toMillis(nanos);
    }

    /** One open being timed. */
    final class Open {

        private final SiteKey key;
        private final String worldName;
        private final long started;
        private volatile long prepared = -1;
        private volatile long loadStarted = -1;
        private volatile long content;

        private Open(@NotNull SiteKey key, @NotNull String worldName, long started) {
            this.key = key;
            this.worldName = worldName;
            this.started = started;
        }

        /** The owner is ready and the world is about to be built. */
        void prepared() {
            prepared = clock.getAsLong();
        }

        /** The open is over. Only one that succeeded is recorded. */
        void finished(boolean succeeded) {
            opening.remove(worldName, this);
            if (succeeded && prepared >= 0) {
                final long prepare = prepared - started;
                record(this, prepare, Math.max(0, clock.getAsLong() - prepared - content));
            }
        }
    }
}
