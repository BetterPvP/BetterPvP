package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Every outdated server hears it on every round until it is gone, and a failed look skips a round, nothing more. */
class RolloutAnnouncerTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final ServerPool pool = mock(ServerPool.class);
    private final Connection connection = mock(Connection.class);
    private final RolloutAnnouncer announcer = new RolloutAnnouncer(pool, connection, "bpvp", "placement");

    @AfterEach
    void tearDown() {
        announcer.close();
    }

    @Test
    void eachOutdatedServerIsToldOnEveryRound() throws Exception {
        when(pool.outdated()).thenReturn(List.of("camp-old-1", "camp-old-2"));

        announcer.announce();
        announcer.announce();

        assertEquals(List.of("camp-old-1", "camp-old-2", "camp-old-1", "camp-old-2"), toldServers(4));
    }

    @Test
    void aServerThatIsGoneIsToldNoMore() throws Exception {
        when(pool.outdated()).thenReturn(List.of("camp-old-1", "camp-old-2"), List.of("camp-old-2"));

        announcer.announce();
        announcer.announce();

        assertEquals(List.of("camp-old-1", "camp-old-2", "camp-old-2"), toldServers(3));
    }

    @Test
    void theMessageComesFromPlacementWithoutCorrelation() throws Exception {
        when(pool.outdated()).thenReturn(List.of("camp-old-1"));

        announcer.announce();

        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).publish(eq("bpvp.bus.server.outdated"), body.capture());
        final NetworkEnvelope told = codec.decode(body.getValue());
        assertEquals(RolloutMessages.OUTDATED, told.getTopic());
        assertEquals("placement", told.getOrigin());
        assertNull(told.getCorrelationId());
        assertEquals(Map.of(RolloutMessages.SERVER, "camp-old-1"), told.getPayload());
    }

    @Test
    void aPoolThatCannotBeReadTellsNobodyThisRound() throws Exception {
        when(pool.outdated()).thenThrow(new IOException("Kubernetes is down")).thenReturn(List.of("camp-old-1"));

        announcer.announce();
        verify(connection, never()).publish(any(String.class), any(byte[].class));

        announcer.announce();
        assertEquals(List.of("camp-old-1"), toldServers(1));
    }

    @Test
    void startedItAnnouncesOnItsOwn() throws Exception {
        when(pool.outdated()).thenReturn(List.of("camp-old-1"));

        announcer.start(Duration.ofMillis(20));

        verify(connection, timeout(2_000).atLeast(2)).publish(eq("bpvp.bus.server.outdated"), any(byte[].class));
    }

    private List<String> toldServers(int count) throws IOException {
        final ArgumentCaptor<byte[]> bodies = ArgumentCaptor.forClass(byte[].class);
        verify(connection, times(count)).publish(eq("bpvp.bus.server.outdated"), bodies.capture());
        final List<String> servers = new ArrayList<>();
        for (byte[] body : bodies.getAllValues()) {
            servers.add(codec.decode(body).getPayload().get(RolloutMessages.SERVER));
        }
        return servers;
    }

}
