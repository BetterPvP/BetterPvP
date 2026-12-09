package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamManagement;
import io.nats.client.api.StorageType;
import io.nats.client.api.StreamConfiguration;
import io.nats.client.api.StreamInfo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** An existing bucket's stream is given the replicas asked for, and keeps everything else it had. */
class BucketReplicasTest {

    private static final Duration TTL = Duration.ofSeconds(6);

    private final Connection connection = mock(Connection.class);
    private final List<Long> pauses = new ArrayList<>();

    @Test
    void aBucketWithFewerReplicasKeepsItsDuplicateWindowAndAgeWhenRaised() throws Exception {
        final JetStreamManagement streams = stream(connection, "bpvp-sessions-owner", 1);

        BucketReplicas.match(connection, "bpvp-sessions-owner", 3);

        final ArgumentCaptor<StreamConfiguration> config = ArgumentCaptor.forClass(StreamConfiguration.class);
        verify(streams).updateStream(config.capture());
        assertEquals("KV_bpvp-sessions-owner", config.getValue().getName());
        assertEquals(3, config.getValue().getReplicas());
        // NATS refuses a duplicate window longer than the entries live
        assertEquals(TTL, config.getValue().getDuplicateWindow());
        assertEquals(TTL, config.getValue().getMaxAge());
        assertEquals(StorageType.File, config.getValue().getStorageType());
    }

    @Test
    void aBucketWithTheRightReplicasIsLeftAlone() throws Exception {
        final JetStreamManagement streams = stream(connection, "bpvp-sessions-owner", 3);

        BucketReplicas.match(connection, "bpvp-sessions-owner", 3);

        verify(streams, never()).updateStream(any());
    }

    @Test
    void aRaiseRefusedWhileTheClusterGathersIsTriedAgain() throws Exception {
        final JetStreamManagement streams = stream(connection, "bpvp-sessions-owner", 1);
        when(streams.updateStream(any())).thenThrow(mock(JetStreamApiException.class)).thenReturn(null);

        BucketReplicas.match(connection, "bpvp-sessions-owner", 3, pauses::add);

        verify(streams, times(2)).updateStream(any());
        assertEquals(List.of(500L), pauses);
    }

    @Test
    void aRaiseRefusedEveryTimeIsOnlyLoggedAfterLongerAndLongerWaits() throws Exception {
        final JetStreamManagement streams = stream(connection, "bpvp-sessions-owner", 1);
        when(streams.updateStream(any())).thenThrow(mock(JetStreamApiException.class));

        assertDoesNotThrow(() -> BucketReplicas.match(connection, "bpvp-sessions-owner", 3, pauses::add));

        verify(streams, times(4)).updateStream(any());
        assertEquals(List.of(500L, 1_000L, 2_000L), pauses);
    }

    @Test
    void aWaitThatIsInterruptedStopsTryingAndKeepsTheInterrupt() throws Exception {
        final JetStreamManagement streams = stream(connection, "bpvp-sessions-owner", 1);
        when(streams.updateStream(any())).thenThrow(mock(JetStreamApiException.class));

        try {
            BucketReplicas.match(connection, "bpvp-sessions-owner", 3, millis -> {
                throw new InterruptedException();
            });
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        verify(streams, times(1)).updateStream(any());
    }

    @Test
    void aBucketWhoseStreamCannotBeReadFailsToOpen() throws Exception {
        final JetStreamManagement streams = mock(JetStreamManagement.class);
        when(connection.jetStreamManagement()).thenReturn(streams);
        when(streams.getStreamInfo("KV_bpvp-sessions-owner")).thenThrow(mock(JetStreamApiException.class));

        assertThrows(IOException.class, () -> BucketReplicas.match(connection, "bpvp-sessions-owner", 3));
    }

    /** Makes {@code connection} report the bucket's stream as a key-value bucket made with a six-second TTL. */
    static JetStreamManagement stream(Connection connection, String bucket, int replicas) throws Exception {
        final StreamInfo info = mock(StreamInfo.class);
        when(info.getConfiguration()).thenReturn(StreamConfiguration.builder()
                .name("KV_" + bucket)
                .subjects("$KV." + bucket + ".>")
                .maxMessagesPerSubject(1)
                .storageType(StorageType.File)
                .replicas(replicas)
                .maxAge(TTL)
                .duplicateWindow(TTL)
                .build());
        final JetStreamManagement streams = mock(JetStreamManagement.class);
        when(streams.getStreamInfo("KV_" + bucket)).thenReturn(info);
        when(connection.jetStreamManagement()).thenReturn(streams);
        return streams;
    }
}
