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
    private static final int ATTEMPTS = 4;
    private static final long FIRST_BACKOFF_MILLIS = 500;

    private BucketReplicas() {
    }

    /**
     * Raises or lowers the bucket {@code bucket} to {@code replicas}. A cluster still gathering its nodes refuses for a
     * moment, so a refusal is tried again a few times, waiting longer each time, before it is logged and the bucket
     * keeps what it had.
     */
    public static void match(@NotNull Connection connection, @NotNull String bucket, int replicas) throws IOException {
        match(connection, bucket, replicas, Thread::sleep);
    }

    static void match(@NotNull Connection connection, @NotNull String bucket, int replicas, @NotNull Pause pause)
            throws IOException {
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
        // The stream, not the key-value config: that one rebuilds a two-minute duplicate window NATS refuses for a
        // bucket whose entries live less long
        final StreamConfiguration raised = StreamConfiguration.builder(existing).replicas(replicas).build();
        long backoff = FIRST_BACKOFF_MILLIS;
        for (int attempt = 1; ; attempt++) {
            try {
                management.updateStream(raised);
                LOG.log(System.Logger.Level.INFO, "Gave the bucket " + bucket + " " + replicas + " replicas");
                return;
            } catch (JetStreamApiException refused) {
                if (attempt == ATTEMPTS) {
                    LOG.log(System.Logger.Level.WARNING, "Could not give the bucket " + bucket + " " + replicas
                            + " replicas, so it keeps " + existing.getReplicas(), refused);
                    return;
                }
                LOG.log(System.Logger.Level.INFO, "NATS refused " + replicas + " replicas for the bucket " + bucket
                        + " (" + refused.getMessage() + "), trying again");
            }
            try {
                pause.millis(backoff);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
            backoff *= 2;
        }
    }

    /** Waits between attempts. A test passes one that does not wait. */
    @FunctionalInterface
    interface Pause {
        void millis(long millis) throws InterruptedException;
    }
}
