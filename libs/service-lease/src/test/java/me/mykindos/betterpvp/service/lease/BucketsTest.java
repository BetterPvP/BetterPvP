package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamManagement;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.StorageType;
import io.nats.client.api.StreamConfiguration;
import io.nats.client.api.StreamInfo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A bucket another version made with fewer replicas has its stream raised, keeping its duplicate window. */
class BucketsTest {

    private static final Duration TTL = Duration.ofSeconds(30);

    private final Connection connection = mock(Connection.class);
    private final KeyValueManagement management = mock(KeyValueManagement.class);
    private final JetStreamManagement streams = mock(JetStreamManagement.class);
    private final KeyValue bucket = mock(KeyValue.class);

    @Test
    void aBucketWithFewerReplicasIsRaised() throws Exception {
        existing(1);

        Buckets.open(connection, "bpvp-arrivals", TTL, StorageType.Memory, 3);

        final ArgumentCaptor<StreamConfiguration> config = ArgumentCaptor.forClass(StreamConfiguration.class);
        verify(streams).updateStream(config.capture());
        assertEquals("KV_bpvp-arrivals", config.getValue().getName());
        assertEquals(3, config.getValue().getReplicas());
        assertEquals(TTL, config.getValue().getDuplicateWindow());
        assertEquals(StorageType.Memory, config.getValue().getStorageType());
        verify(management, never()).update(any());
    }

    @Test
    void aBucketWithTheRightReplicasIsLeftAlone() throws Exception {
        existing(3);

        Buckets.open(connection, "bpvp-arrivals", TTL, StorageType.Memory, 3);

        verify(streams, never()).updateStream(any());
        verify(management, never()).create(any());
    }

    @Test
    void aRaiseNatsRefusesStillOpensTheBucket() throws Exception {
        existing(1);
        when(streams.updateStream(any())).thenThrow(mock(JetStreamApiException.class));

        assertSame(bucket, Buckets.open(connection, "bpvp-arrivals", TTL, StorageType.Memory, 3));
        verify(management, never()).create(any());
    }

    private void existing(int replicas) throws Exception {
        final StreamInfo info = mock(StreamInfo.class);
        when(info.getConfiguration()).thenReturn(StreamConfiguration.builder()
                .name("KV_bpvp-arrivals")
                .subjects("$KV.bpvp-arrivals.>")
                .maxMessagesPerSubject(1)
                .storageType(StorageType.Memory)
                .replicas(replicas)
                .maxAge(TTL)
                .duplicateWindow(TTL)
                .build());
        when(connection.keyValueManagement()).thenReturn(management);
        when(connection.jetStreamManagement()).thenReturn(streams);
        when(streams.getStreamInfo("KV_bpvp-arrivals")).thenReturn(info);
        when(connection.keyValue("bpvp-arrivals")).thenReturn(bucket);
    }
}
