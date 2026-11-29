package me.mykindos.betterpvp.core.framework.net;

import io.nats.client.Connection;
import io.nats.client.KeyValue;
import io.nats.client.api.KeyValueEntry;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** What the directory answers when NATS cannot, for a question whose wrong answer opens a world twice. */
class NatsSiteDirectoryFailureTest {

    private final KeyValue instances = mock(KeyValue.class);
    private final KeyValue hosts = mock(KeyValue.class);
    private final NatsSiteDirectory directory = new NatsSiteDirectory(mock(Connection.class), () -> "Clans-1",
            instances, mock(KeyValue.class), mock(KeyValue.class), mock(KeyValue.class), hosts);

    @Test
    void anOwnedSiteWhoseHostCannotBeReadIsNotHandedToTheAsker() throws Exception {
        when(hosts.create(anyString(), any(byte[].class))).thenThrow(new IOException("NATS is down"));

        // Two servers both told to host it would open the same owned world twice
        assertThrows(CompletionException.class, () -> directory.stickyHost("camp", 7L, "Clans-1").join());
    }

    @Test
    void oneUnreadableInstanceDoesNotHideTheRest() throws Exception {
        final UUID good = UUID.randomUUID();
        when(instances.keys(anyString())).thenReturn(List.of("bad", "good"));
        final KeyValueEntry bad = entry(Map.of("id", "not-a-uuid", "site", "hub"));
        final KeyValueEntry fine = entry(Map.of("id", good.toString(), "site", "hub", "server", "Clans-2",
                "world", "sites/hub/1", "ready", "true"));
        when(instances.get("bad")).thenReturn(bad);
        when(instances.get("good")).thenReturn(fine);

        final List<RemoteInstance> found = directory.lookup("hub", 0L).join();

        assertEquals(1, found.size());
        assertEquals(good, found.getFirst().getId());
    }

    private static KeyValueEntry entry(Map<String, String> fields) {
        final KeyValueEntry entry = mock(KeyValueEntry.class);
        when(entry.getValue()).thenReturn(new EnvelopeCodec().encodeFields(fields));
        return entry;
    }
}
