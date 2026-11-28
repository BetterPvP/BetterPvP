package me.mykindos.betterpvp.core.framework.net;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.api.KeyValueEntry;
import io.nats.client.api.StorageType;
import lombok.CustomLog;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Labels as keys in the {@code <prefix>-labels} bucket, whose TTL is the lease. Taking a label is a create, which
 * NATS lets only one server win, and renewing one is an update against the revision this server last saw.
 */
@CustomLog
public class NatsLabelLeases implements LabelLeases {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final KeyValue labels;
    private final Duration lease;

    private NatsLabelLeases(@NotNull KeyValue labels, @NotNull Duration lease) {
        this.labels = labels;
        this.lease = lease;
    }

    /**
     * Opens the bucket, creating it if it does not exist yet.
     *
     * @return the leases, or {@code null} if JetStream cannot be used here
     */
    public static @Nullable NatsLabelLeases open(@NotNull Connection connection, @NotNull String prefix, int replicas,
                                                 @NotNull Duration lease) {
        try {
            return new NatsLabelLeases(NatsSiteDirectory.bucket(connection, connection.keyValueManagement(),
                    DirectoryKeys.labels(prefix), lease, StorageType.Memory, replicas), lease);
        } catch (IOException | JetStreamApiException exception) {
            log.warn("Could not open the NATS label bucket, is JetStream enabled?", exception).submit();
            return null;
        }
    }

    @Override
    public @NotNull Duration lease() {
        return lease;
    }

    @Override
    public @NotNull String claim(@NotNull String role, @NotNull String server) throws IOException {
        try {
            final String stem = role + "-";
            final Set<String> taken = new HashSet<>();
            for (String key : labels.keys()) {
                if (!key.startsWith(stem)) {
                    continue;
                }
                taken.add(key);

                // A server that restarted inside its lease gets its own label back
                final KeyValueEntry entry = labels.get(key);
                if (entry != null && server.equals(holder(entry))) {
                    labels.update(key, fields(key, role, server), entry.getRevision());
                    return key;
                }
            }

            final int last = taken.size() + 64;
            for (int n = 1; n <= last; n++) {
                final String label = stem + n;
                if (taken.contains(label)) {
                    continue;
                }
                try {
                    labels.create(label, fields(label, role, server));
                    return label;
                } catch (JetStreamApiException claimedElsewhere) {
                    taken.add(label);
                }
            }
            throw new IOException("Every label for " + role + " was claimed while this server looked");
        } catch (JetStreamApiException exception) {
            throw new IOException(exception);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(interrupted);
        }
    }

    @Override
    public boolean renew(@NotNull String label, @NotNull String role, @NotNull String server) throws IOException {
        try {
            final KeyValueEntry entry = labels.get(label);
            if (entry == null) {
                // The lease ran out while NATS was unreachable, or NATS lost the bucket
                labels.create(label, fields(label, role, server));
                return true;
            }
            if (!server.equals(holder(entry))) {
                return false;
            }
            labels.update(label, fields(label, role, server), entry.getRevision());
            return true;
        } catch (JetStreamApiException lostRace) {
            log.warn("Lost the label {} while renewing it", label, lostRace).submit();
            return false;
        }
    }

    @Override
    public @NotNull Optional<String> holder(@NotNull String label) throws IOException {
        try {
            final KeyValueEntry entry = labels.get(DirectoryKeys.token(label));
            return entry == null ? Optional.empty() : Optional.ofNullable(holder(entry));
        } catch (JetStreamApiException exception) {
            throw new IOException(exception);
        }
    }

    @Override
    public void release(@NotNull String label, @NotNull String server) throws IOException {
        try {
            final KeyValueEntry entry = labels.get(label);
            if (entry != null && server.equals(holder(entry))) {
                labels.delete(label, entry.getRevision());
            }
        } catch (JetStreamApiException exception) {
            throw new IOException(exception);
        }
    }

    @Override
    public @NotNull Map<String, String> labelsByServer() throws IOException {
        try {
            final Map<String, String> labelsByServer = new HashMap<>();
            for (String label : labels.keys()) {
                final KeyValueEntry entry = labels.get(label);
                final String server = entry == null ? null : holder(entry);
                if (server != null) {
                    labelsByServer.put(server, label);
                }
            }
            return labelsByServer;
        } catch (JetStreamApiException exception) {
            throw new IOException(exception);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(interrupted);
        }
    }

    private @Nullable String holder(@NotNull KeyValueEntry entry) throws IOException {
        return entry.getValue() == null ? null : codec.decodeFields(entry.getValue()).get("server");
    }

    private byte @NotNull [] fields(@NotNull String label, @NotNull String role, @NotNull String server) {
        return codec.encodeFields(Map.of("label", label, "server", server, "role", role));
    }
}
