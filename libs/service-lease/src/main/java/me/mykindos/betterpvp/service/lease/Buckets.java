package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.KeyValueConfiguration;
import io.nats.client.api.StorageType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.time.Duration;

/** Opens a JetStream bucket the way every server and service does, creating it when nothing has yet. */
public final class Buckets {

    private Buckets() {
    }

    /**
     * A bucket made with fewer replicas is raised to {@code replicas}.
     *
     * @param ttl how long an entry lives, or null for ever
     */
    public static @NotNull KeyValue open(@NotNull Connection connection, @NotNull String name, @Nullable Duration ttl,
                                         @NotNull StorageType storage, int replicas) throws IOException {
        try {
            final KeyValueManagement management = connection.keyValueManagement();
            try {
                management.getStatus(name);
                BucketReplicas.match(connection, name, replicas);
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
