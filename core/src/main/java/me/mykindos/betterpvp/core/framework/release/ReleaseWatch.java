package me.mykindos.betterpvp.core.framework.release;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.LabelLeases;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Turns changes in Postgres into {@link ReleaseMessages} on the bus. The admin console and the pack server only write
 * Postgres, so one server, whichever holds the duty, reads the {@link ReleaseMarkers} every few seconds and tells the
 * rest. Every other server and proxy only listens.
 */
@Singleton
@BPvPListener
@CustomLog
public class ReleaseWatch implements Listener {

    private final MessageBus bus;
    private final Supplier<LabelLeases> duties;
    private final ReleaseMarkers markers;
    private final Supplier<String> server;
    private final LongSupplier clock;

    /** The marker last published for each topic, and for each channel of a pack. */
    private final Map<String, String> published = new HashMap<>();
    private long lastRepeat = Long.MIN_VALUE;

    @Inject
    public ReleaseWatch(@NotNull MessageBus bus, @NotNull NetworkLayer network, @NotNull ReleaseMarkers markers) {
        this(bus, network::duties, markers, () -> Core.getCurrentRealm().getServer().getName(), System::currentTimeMillis);
    }

    public ReleaseWatch(@NotNull MessageBus bus, @NotNull Supplier<LabelLeases> duties, @NotNull ReleaseMarkers markers,
                 @NotNull Supplier<String> server, @NotNull LongSupplier clock) {
        this.bus = bus;
        this.duties = duties;
        this.markers = markers;
        this.server = server;
        this.clock = clock;
    }

    @UpdateEvent(delay = 5000, isAsync = true)
    public synchronized void watch() {
        if (!holdsDuty()) {
            // Whoever takes the duty next starts from what it reads, not from what this server last said.
            published.clear();
            lastRepeat = Long.MIN_VALUE;
            return;
        }

        final long now = clock.getAsLong();
        final boolean repeat = lastRepeat == Long.MIN_VALUE
                || now - lastRepeat >= ReleaseMessages.REPEAT_INTERVAL_SECONDS * 1000L;
        if (repeat) {
            lastRepeat = now;
        }

        try {
            announce(ReleaseMessages.CONTENT, null, markers.content(), repeat);
            announce(ReleaseMessages.TUNING, null, markers.tuning(), repeat);
            markers.packs().forEach((channel, marker) -> announce(ReleaseMessages.PACK, channel, marker, repeat));
        } catch (RuntimeException exception) {
            log.warn("Could not read what has been released, trying again shortly", exception).submit();
        }
    }

    private boolean holdsDuty() {
        try {
            return duties.get().renew("release-watch", "release-watch", server.get());
        } catch (Exception exception) {
            log.warn("Could not renew the release watch", exception).submit();
            return false;
        }
    }

    private void announce(@NotNull String topic, @Nullable String channel, @NotNull String marker, boolean repeat) {
        final String key = channel == null ? topic : topic + "/" + channel;
        if (!repeat && marker.equals(published.get(key))) {
            return;
        }
        published.put(key, marker);

        final Map<String, String> payload = new HashMap<>();
        payload.put(ReleaseMessages.MARKER, marker);
        if (channel != null) {
            payload.put(ReleaseMessages.CHANNEL, channel);
        }
        bus.publish(BusMessage.of(topic, payload));
    }
}
