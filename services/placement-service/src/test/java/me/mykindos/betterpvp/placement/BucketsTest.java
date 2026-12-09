package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.KeyValueConfiguration;
import io.nats.client.api.KeyValueStatus;
import io.nats.client.api.StorageType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A bucket another version made with fewer replicas is raised to the replicas asked for. */
class BucketsTest {

    private final Connection connection = mock(Connection.class);
    private final KeyValueManagement management = mock(KeyValueManagement.class);
    private final KeyValue bucket = mock(KeyValue.class);

    @Test
    void aBucketWithFewerReplicasIsRaised() throws Exception {
        existing(1);

        Buckets.open(connection, "bpvp-leases", null, StorageType.File, 3);

        final ArgumentCaptor<KeyValueConfiguration> config = ArgumentCaptor.forClass(KeyValueConfiguration.class);
        verify(management).update(config.capture());
        assertEquals("bpvp-leases", config.getValue().getBucketName());
        assertEquals(3, config.getValue().getReplicas());
        assertEquals(StorageType.File, config.getValue().getStorageType());
    }

    @Test
    void aBucketWithTheRightReplicasIsLeftAlone() throws Exception {
        existing(3);

        Buckets.open(connection, "bpvp-leases", null, StorageType.File, 3);

        verify(management, never()).update(any());
        verify(management, never()).create(any());
    }

    @Test
    void aRaiseNatsRefusesStillOpensTheBucket() throws Exception {
        existing(1);
        when(management.update(any())).thenThrow(mock(JetStreamApiException.class));

        assertSame(bucket, Buckets.open(connection, "bpvp-leases", null, StorageType.File, 3));
        verify(management, never()).create(any());
    }

    private void existing(int replicas) throws Exception {
        final KeyValueStatus status = mock(KeyValueStatus.class);
        when(status.getConfiguration()).thenReturn(KeyValueConfiguration.builder()
                .name("bpvp-leases")
                .maxHistoryPerKey(1)
                .storageType(StorageType.File)
                .replicas(replicas)
                .build());
        when(connection.keyValueManagement()).thenReturn(management);
        when(management.getStatus("bpvp-leases")).thenReturn(status);
        when(connection.keyValue("bpvp-leases")).thenReturn(bucket);
    }
}
