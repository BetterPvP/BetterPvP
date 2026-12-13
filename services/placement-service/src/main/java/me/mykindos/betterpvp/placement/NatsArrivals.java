package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.KeyValue;
import io.nats.client.api.StorageType;
import lombok.extern.java.Log;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.service.lease.Buckets;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** Arrivals in the {@code <prefix>-arrivals} bucket the servers claim them from, laid out as {@link DirectoryKeys} describes. */
@Log
public class NatsArrivals implements Arrivals {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final KeyValue arrivals;

    private NatsArrivals(KeyValue arrivals) {
        this.arrivals = arrivals;
    }

    public static NatsArrivals open(Connection connection, String prefix, int replicas) throws IOException {
        return new NatsArrivals(Buckets.open(connection, DirectoryKeys.arrivals(prefix), Duration.ofSeconds(60),
                StorageType.Memory, replicas));
    }

    @Override
    public void expect(UUID player, String siteId, long ownerId, String server) {
        try {
            arrivals.put(player.toString(), codec.encodeFields(Map.of(
                    "instance", UUID.randomUUID().toString(),
                    "site", siteId,
                    "owner", Long.toString(ownerId),
                    "server", server,
                    "world", "")));
        } catch (Exception exception) {
            log.log(Level.WARNING, "Could not record that " + player + " is on their way to " + siteId, exception);
        }
    }
}
