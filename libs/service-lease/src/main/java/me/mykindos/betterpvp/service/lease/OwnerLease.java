package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.KeyValueConfiguration;
import io.nats.client.api.KeyValueEntry;
import io.nats.client.api.StorageType;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * The right to answer session requests, held as one key in a JetStream bucket whose TTL is the lease. Taking it is a
 * create, which NATS lets only one instance win, and keeping it is an update against the revision this instance last
 * wrote. An owner that stops renewing loses the key once the TTL runs out.
 */
public class OwnerLease {

    private static final System.Logger LOG = System.getLogger(OwnerLease.class.getName());
    private static final String KEY = "owner";

    private final KeyValue bucket;
    private final String instance;
    private final Duration ttl;
    private volatile boolean followsEarlierOwner;
    private volatile long lastWritten;

    /** Over a bucket already opened, or none for a lease a test keeps in memory instead. */
    protected OwnerLease(KeyValue bucket, @NotNull String instance, @NotNull Duration ttl) {
        this.bucket = bucket;
        this.instance = instance;
        this.ttl = ttl;
    }

    /**
     * Opens the bucket {@code <prefix>-<service>-owner}, creating it if no instance has yet. A bucket made with fewer
     * replicas is raised to {@code replicas}, since a bucket on one NATS node stops every request while that node is
     * down.
     */
    public static @NotNull OwnerLease open(@NotNull Connection connection, @NotNull String prefix,
                                           @NotNull String service, @NotNull String instance,
                                           @NotNull Duration ttl, int replicas) throws IOException {
        final String name = prefix + "-" + service + "-owner";
        try {
            final KeyValueManagement management = connection.keyValueManagement();
            try {
                final KeyValueConfiguration existing = management.getStatus(name).getConfiguration();
                if (existing.getReplicas() != replicas) {
                    try {
                        management.update(KeyValueConfiguration.builder(existing).replicas(replicas).build());
                    } catch (JetStreamApiException tooFewNodes) {
                        LOG.log(System.Logger.Level.WARNING, "Could not give the bucket " + name + " " + replicas
                                + " replicas, so it keeps " + existing.getReplicas(), tooFewNodes);
                    }
                }
            } catch (JetStreamApiException missing) {
                try {
                    management.create(KeyValueConfiguration.builder()
                            .name(name)
                            .maxHistoryPerKey(1)
                            // On disk, so a NATS restart does not hand the lease to whichever instance asks first
                            .storageType(StorageType.File)
                            .replicas(replicas)
                            .ttl(ttl)
                            .build());
                } catch (JetStreamApiException raced) {
                    // Another instance made it first, or JetStream is off. Asking again tells the two apart.
                    management.getStatus(name);
                }
            }
            return new OwnerLease(connection.keyValue(name), instance, ttl);
        } catch (JetStreamApiException exception) {
            throw new IOException("Could not open the bucket " + name, exception);
        }
    }

    public @NotNull Duration ttl() {
        return ttl;
    }

    public @NotNull String instance() {
        return instance;
    }

    /**
     * Whether an earlier instance held the lease before this one last took it. Every write to the key raises its
     * revision, so a first take at revision 1 means no instance has answered on this network before.
     */
    public boolean followsEarlierOwner() {
        return followsEarlierOwner;
    }

    /** @return whether this instance holds the lease now, false when another one does */
    public boolean acquire() throws IOException {
        try {
            lastWritten = bucket.create(KEY, instance.getBytes(StandardCharsets.UTF_8));
            followsEarlierOwner = lastWritten > 1;
            return true;
        } catch (JetStreamApiException taken) {
            return false;
        }
    }

    /**
     * @return whether this instance still holds the lease, false once another one took it, even if that one has let
     * it go since
     */
    public boolean renew() throws IOException {
        try {
            final KeyValueEntry entry = bucket.get(KEY);
            if (entry == null) {
                return retake();
            }
            if (!instance.equals(entry.getValueAsString())) {
                return false;
            }
            lastWritten = bucket.update(KEY, instance.getBytes(StandardCharsets.UTF_8), entry.getRevision());
            return true;
        } catch (JetStreamApiException lostRace) {
            return false;
        }
    }

    /**
     * Takes back a key that is gone. When the TTL ran out with nobody else writing, the new revision follows this
     * instance's last one. A bigger gap means another instance took the key and let it go, and may have decided things
     * this one never heard of, so the key is handed straight back.
     */
    private boolean retake() throws IOException, JetStreamApiException {
        final long previous = lastWritten;
        final long revision = bucket.create(KEY, instance.getBytes(StandardCharsets.UTF_8));
        if (revision == previous + 1) {
            lastWritten = revision;
            return true;
        }
        bucket.delete(KEY, revision);
        return false;
    }

    /** Hands the lease back so the next instance can take it without waiting out the TTL. */
    public void release() throws IOException {
        try {
            final KeyValueEntry entry = bucket.get(KEY);
            if (entry != null && instance.equals(entry.getValueAsString())) {
                bucket.delete(KEY, entry.getRevision());
            }
        } catch (JetStreamApiException alreadyGone) {
            // The key expired or another instance holds it, so there is nothing of ours to hand back
        }
    }
}
