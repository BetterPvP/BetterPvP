package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.KeyValue;
import io.nats.client.KeyValueManagement;
import io.nats.client.api.KeyValueConfiguration;
import io.nats.client.api.KeyValueEntry;
import io.nats.client.api.KeyValueStatus;
import io.nats.client.api.StorageType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** One key whose create only one instance wins, kept by updating against the revision this instance wrote. */
class OwnerLeaseTest {

    private static final Duration TTL = Duration.ofSeconds(6);

    private final KeyValue bucket = mock(KeyValue.class);
    private final OwnerLease lease = new OwnerLease(bucket, "pod-a", TTL);

    @Test
    void theFirstInstanceEverToTakeItFollowsNobody() throws Exception {
        when(bucket.create(eq("owner"), any(byte[].class))).thenReturn(1L);

        assertTrue(lease.acquire());
        assertFalse(lease.followsEarlierOwner());
    }

    @Test
    void takingAKeyThatWasWrittenBeforeFollowsAnEarlierOwner() throws Exception {
        when(bucket.create(eq("owner"), any(byte[].class))).thenReturn(4L);

        assertTrue(lease.acquire());
        assertTrue(lease.followsEarlierOwner());
    }

    @Test
    void aKeyAnotherInstanceCreatedFirstIsNotTaken() throws Exception {
        when(bucket.create(eq("owner"), any(byte[].class))).thenThrow(mock(JetStreamApiException.class));

        assertFalse(lease.acquire());
    }

    @Test
    void renewingUpdatesAgainstTheRevisionItRead() throws Exception {
        held("pod-a", 7);

        assertTrue(lease.renew());
        verify(bucket).update(eq("owner"), any(byte[].class), eq(7L));
    }

    @Test
    void aKeyThatExpiredBetweenRenewalsIsTakenAgain() throws Exception {
        when(bucket.create(eq("owner"), any(byte[].class))).thenReturn(8L, 9L);
        assertTrue(lease.acquire());
        when(bucket.get("owner")).thenReturn(null);

        assertTrue(lease.renew());
        verify(bucket, times(2)).create(eq("owner"), any(byte[].class));
        verify(bucket, never()).delete(anyString(), anyLong());
    }

    @Test
    void aKeyAnotherInstanceTookAndLetGoIsHandedBackNotKept() throws Exception {
        // Revisions 9 to 11 were another instance's take, renewal and release while this one was cut off
        when(bucket.create(eq("owner"), any(byte[].class))).thenReturn(8L, 12L);
        assertTrue(lease.acquire());
        when(bucket.get("owner")).thenReturn(null);

        assertFalse(lease.renew());
        verify(bucket).delete("owner", 12L);
    }

    @Test
    void aRenewalCountsAsThisInstancesLastWrite() throws Exception {
        when(bucket.create(eq("owner"), any(byte[].class))).thenReturn(8L, 10L);
        assertTrue(lease.acquire());
        held("pod-a", 8);
        when(bucket.update(eq("owner"), any(byte[].class), eq(8L))).thenReturn(9L);
        assertTrue(lease.renew());
        when(bucket.get("owner")).thenReturn(null);

        assertTrue(lease.renew(), "revision 10 follows its own renewal at 9");
    }

    @Test
    void aKeyAnotherInstanceHoldsIsNotRenewed() throws Exception {
        held("pod-b", 7);

        assertFalse(lease.renew());
        verify(bucket, never()).update(anyString(), any(byte[].class), anyLong());
    }

    @Test
    void anUpdateThatLosesARaceIsNotARenewal() throws Exception {
        held("pod-a", 7);
        when(bucket.update(eq("owner"), any(byte[].class), eq(7L))).thenThrow(mock(JetStreamApiException.class));

        assertFalse(lease.renew());
    }

    @Test
    void releasingDeletesOnlyItsOwnKey() throws Exception {
        held("pod-a", 7);
        lease.release();
        verify(bucket).delete("owner", 7L);

        held("pod-b", 8);
        lease.release();
        verify(bucket, never()).delete("owner", 8L);
    }

    @Test
    void aKeyThatIsAlreadyGoneIsNothingToReleaseAndNothingToFail() throws Exception {
        held("pod-a", 7);
        doThrow(mock(JetStreamApiException.class)).when(bucket).delete("owner", 7L);

        assertDoesNotThrow(lease::release);
    }

    @Test
    void openingCreatesTheBucketOnDiskWithTheTtlWhenMissing() throws Exception {
        final Connection connection = mock(Connection.class);
        final KeyValueManagement management = mock(KeyValueManagement.class);
        when(connection.keyValueManagement()).thenReturn(management);
        when(management.getStatus("bpvp-sessions-owner")).thenThrow(mock(JetStreamApiException.class));
        when(connection.keyValue("bpvp-sessions-owner")).thenReturn(bucket);

        final OwnerLease opened = OwnerLease.open(connection, "bpvp", "sessions", "pod-a", TTL, 3);

        final ArgumentCaptor<KeyValueConfiguration> config = ArgumentCaptor.forClass(KeyValueConfiguration.class);
        verify(management).create(config.capture());
        assertEquals("bpvp-sessions-owner", config.getValue().getBucketName());
        assertEquals(StorageType.File, config.getValue().getStorageType());
        assertEquals(3, config.getValue().getReplicas());
        assertEquals(TTL, config.getValue().getTtl());
        assertEquals("pod-a", opened.instance());
        assertEquals(TTL, opened.ttl());
    }

    @Test
    void openingAnExistingBucketCreatesNothing() throws Exception {
        final Connection connection = mock(Connection.class);
        final KeyValueManagement management = existing(3);
        when(connection.keyValueManagement()).thenReturn(management);

        OwnerLease.open(connection, "bpvp", "sessions", "pod-a", TTL, 3);

        verify(management, never()).create(any());
        verify(management, never()).update(any());
    }

    @Test
    void openingABucketWithFewerReplicasRaisesThem() throws Exception {
        final Connection connection = mock(Connection.class);
        final KeyValueManagement management = existing(1);
        when(connection.keyValueManagement()).thenReturn(management);

        OwnerLease.open(connection, "bpvp", "sessions", "pod-a", TTL, 3);

        final ArgumentCaptor<KeyValueConfiguration> config = ArgumentCaptor.forClass(KeyValueConfiguration.class);
        verify(management).update(config.capture());
        assertEquals("bpvp-sessions-owner", config.getValue().getBucketName());
        assertEquals(3, config.getValue().getReplicas());
        assertEquals(TTL, config.getValue().getTtl());
        assertEquals(StorageType.File, config.getValue().getStorageType());
    }

    @Test
    void aRaiseNatsRefusesStillOpensTheLease() throws Exception {
        final Connection connection = mock(Connection.class);
        final KeyValueManagement management = existing(1);
        when(connection.keyValueManagement()).thenReturn(management);
        when(management.update(any())).thenThrow(mock(JetStreamApiException.class));
        when(connection.keyValue("bpvp-sessions-owner")).thenReturn(bucket);

        assertDoesNotThrow(() -> OwnerLease.open(connection, "bpvp", "sessions", "pod-a", TTL, 3));
        verify(management, never()).create(any());
    }

    @Test
    void anotherInstanceCreatingTheBucketFirstIsFine() throws Exception {
        final Connection connection = mock(Connection.class);
        final KeyValueManagement management = mock(KeyValueManagement.class);
        when(connection.keyValueManagement()).thenReturn(management);
        when(management.getStatus("bpvp-sessions-owner")).thenThrow(mock(JetStreamApiException.class)).thenReturn(null);
        when(management.create(any())).thenThrow(mock(JetStreamApiException.class));

        assertDoesNotThrow(() -> OwnerLease.open(connection, "bpvp", "sessions", "pod-a", TTL, 1));
        verify(management, times(2)).getStatus("bpvp-sessions-owner");
    }

    @Test
    void withoutJetStreamTheLeaseCannotOpen() throws Exception {
        final Connection connection = mock(Connection.class);
        final KeyValueManagement management = mock(KeyValueManagement.class);
        when(connection.keyValueManagement()).thenReturn(management);
        when(management.getStatus("bpvp-sessions-owner")).thenThrow(mock(JetStreamApiException.class));
        when(management.create(any())).thenThrow(mock(JetStreamApiException.class));

        assertThrows(IOException.class, () -> OwnerLease.open(connection, "bpvp", "sessions", "pod-a", TTL, 1));
    }

    private static KeyValueManagement existing(int replicas) throws Exception {
        final KeyValueStatus status = mock(KeyValueStatus.class);
        when(status.getConfiguration()).thenReturn(KeyValueConfiguration.builder()
                .name("bpvp-sessions-owner")
                .maxHistoryPerKey(1)
                .storageType(StorageType.File)
                .replicas(replicas)
                .ttl(TTL)
                .build());
        final KeyValueManagement management = mock(KeyValueManagement.class);
        when(management.getStatus("bpvp-sessions-owner")).thenReturn(status);
        return management;
    }

    private void held(String instance, long revision) throws Exception {
        final KeyValueEntry entry = mock(KeyValueEntry.class);
        when(entry.getValueAsString()).thenReturn(instance);
        when(entry.getRevision()).thenReturn(revision);
        when(entry.getValue()).thenReturn(instance.getBytes(StandardCharsets.UTF_8));
        when(bucket.get("owner")).thenReturn(entry);
    }

}
