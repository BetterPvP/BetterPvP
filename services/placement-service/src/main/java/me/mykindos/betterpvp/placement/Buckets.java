package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.KeyValueConfiguration;
import io.nats.client.api.StorageType;
import lombok.extern.java.Log;

import java.io.IOException;
import java.time.Duration;
import java.util.logging.Level;

/** Opens a JetStream bucket the way the servers do, creating it when nothing has yet. */
@Log
final class Buckets {

    private Buckets() {
    }

    /**
     * A bucket made with fewer replicas is raised to {@code replicas}.
     *
     * @param ttl how long an entry lives, or null for ever
     */
    static KeyValue open(Connection connection, String name, Duration ttl, StorageType storage, int replicas)
            throws IOException {
        try {
            final KeyValueManagement management = connection.keyValueManagement();
            try {
                final KeyValueConfiguration existing = management.getStatus(name).getConfiguration();
                if (existing.getReplicas() != replicas) {
                    try {
                        management.update(KeyValueConfiguration.builder(existing).replicas(replicas).build());
                    } catch (JetStreamApiException tooFewNodes) {
                        log.log(Level.WARNING, "Could not give the bucket " + name + " " + replicas
                                + " replicas, so it keeps " + existing.getReplicas(), tooFewNodes);
                    }
                }
            } catch (JetStreamApiException missing) {
                final KeyValueConfiguration.Builder config = KeyValueConfiguration.builder()
                        .name(name)
                        .maxHistoryPerKey(1)
                        .storageType(storage)
                        .replicas(replicas);
                if (ttl != null) {
                    config.ttl(ttl);
                }
                try {
                    management.create(config.build());
                } catch (JetStreamApiException raced) {
                    // Another replica or server made it first, or JetStream is off. Asking again tells the two apart.
                    management.getStatus(name);
                }
            }
            return connection.keyValue(name);
        } catch (JetStreamApiException exception) {
            throw new IOException("Could not open the bucket " + name, exception);
        }
    }
}
