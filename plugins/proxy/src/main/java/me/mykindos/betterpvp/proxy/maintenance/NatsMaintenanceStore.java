package me.mykindos.betterpvp.proxy.maintenance;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.KeyValueConfiguration;
import io.nats.client.api.KeyValueEntry;
import io.nats.client.api.KeyValueOperation;
import io.nats.client.api.KeyValueWatcher;
import io.nats.client.api.StorageType;
import io.nats.client.impl.NatsKeyValueWatchSubscription;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Keeps maintenance in the JetStream key-value bucket {@code <prefix>-maintenance}: the key {@code enabled} holds
 * {@code true} or {@code false}, and {@code <list>.<name>} holds a name on a {@link MaintenanceList}.
 */
public class NatsMaintenanceStore implements MaintenanceStore {

    private final KeyValue bucket;
    private final NatsKeyValueWatchSubscription watch;

    private NatsMaintenanceStore(KeyValue bucket, MaintenanceState state, Logger logger)
            throws IOException, JetStreamApiException {
        this.bucket = bucket;
        final CountDownLatch loaded = new CountDownLatch(1);
        try {
            this.watch = bucket.watchAll(new KeyValueWatcher() {
                @Override
                public void watch(KeyValueEntry entry) {
                    apply(state, entry);
                }

                @Override
                public void endOfData() {
                    loaded.countDown();
                }
            });
            if (!loaded.await(10, TimeUnit.SECONDS)) {
                logger.warn("Maintenance took more than 10 seconds to load, starting with what arrived");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted watching maintenance", interrupted);
        }
        logger.info("Maintenance is {}", state.isEnabled() ? "on" : "off");
    }

    /** Opens the bucket, making it when no proxy has yet, and loads it into {@code state} before returning. */
    public static NatsMaintenanceStore open(Connection connection, String prefix, int replicas, MaintenanceState state,
                                            Logger logger) throws IOException {
        final String name = prefix + "-maintenance";
        try {
            final KeyValueManagement management = connection.keyValueManagement();
            try {
                management.getStatus(name);
            } catch (JetStreamApiException missing) {
                try {
                    management.create(KeyValueConfiguration.builder()
                            .name(name)
                            .maxHistoryPerKey(1)
                            .storageType(StorageType.File)
                            .replicas(replicas)
                            .build());
                } catch (JetStreamApiException raced) {
                    // Another proxy made it first, or JetStream is off. Asking again tells the two apart.
                    management.getStatus(name);
                }
            }
            return new NatsMaintenanceStore(connection.keyValue(name), state, logger);
        } catch (JetStreamApiException exception) {
            throw new IOException("Could not open " + name + ", is JetStream enabled?", exception);
        }
    }

    private static void apply(MaintenanceState state, KeyValueEntry entry) {
        final boolean present = entry.getOperation() == KeyValueOperation.PUT;
        final String key = entry.getKey();
        if (key.equals("enabled")) {
            state.setEnabled(present && "true".equals(entry.getValueAsString()));
            return;
        }
        for (MaintenanceList list : MaintenanceList.values()) {
            final String prefix = list.key() + ".";
            if (key.startsWith(prefix)) {
                final String name = key.substring(prefix.length());
                if (present) {
                    state.add(list, name);
                } else {
                    state.remove(list, name);
                }
            }
        }
    }

    @Override
    public void setEnabled(boolean enabled) throws IOException {
        put("enabled", Boolean.toString(enabled));
    }

    @Override
    public void add(MaintenanceList list, String name) throws IOException {
        put(key(list, name), name);
    }

    @Override
    public void remove(MaintenanceList list, String name) throws IOException {
        try {
            bucket.delete(key(list, name));
        } catch (JetStreamApiException exception) {
            throw new IOException(exception);
        }
    }

    private void put(String key, String value) throws IOException {
        try {
            bucket.put(key, value.getBytes(StandardCharsets.UTF_8));
        } catch (JetStreamApiException exception) {
            throw new IOException(exception);
        }
    }

    private static String key(MaintenanceList list, String name) {
        return list.key() + "." + MaintenanceState.normalize(name);
    }

    @Override
    public void close() {
        watch.unsubscribe();
    }
}
