package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamManagement;
import io.nats.client.api.StreamConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;

/** Sets an existing bucket's stream to the replica count asked for. */
public final class BucketReplicas {

    private static final System.Logger LOG = System.getLogger(BucketReplicas.class.getName());

    private BucketReplicas() {
    }

    /** Raises or lowers the bucket {@code bucket} to {@code replicas}, logging when NATS refuses. */
    public static void match(@NotNull Connection connection, @NotNull String bucket, int replicas) throws IOException {
        final String stream = "KV_" + bucket;
        final JetStreamManagement management = connection.jetStreamManagement();
        final StreamConfiguration existing;
        try {
            existing = management.getStreamInfo(stream).getConfiguration();
        } catch (JetStreamApiException missing) {
            throw new IOException("Could not read the bucket " + bucket, missing);
        }
        if (existing.getReplicas() == replicas) {
            return;
        }
        try {
            // The stream, not the key-value config: that one rebuilds a two-minute duplicate window NATS refuses
            // for a bucket whose entries live less long
            management.updateStream(StreamConfiguration.builder(existing).replicas(replicas).build());
            LOG.log(System.Logger.Level.INFO, "Gave the bucket " + bucket + " " + replicas + " replicas");
        } catch (JetStreamApiException refused) {
            LOG.log(System.Logger.Level.WARNING, "Could not give the bucket " + bucket + " " + replicas
                    + " replicas, so it keeps " + existing.getReplicas(), refused);
        }
    }
}
