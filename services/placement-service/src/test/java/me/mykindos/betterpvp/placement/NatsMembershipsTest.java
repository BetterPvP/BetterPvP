package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Message;
import me.mykindos.betterpvp.clans.protocol.ClanMembership;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Placement asks Clans which clan a joining player is in, and any doubt is unknown, never "no clan". */
class NatsMembershipsTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection connection = mock(Connection.class);
    private final NatsMemberships memberships = new NatsMemberships(connection, "bpvp", "network", Duration.ofSeconds(2));
    private final UUID player = UUID.randomUUID();

    @AfterEach
    void clearInterrupt() {
        Thread.interrupted();
    }

    @Test
    void aPlayerInAClanIsInThatClan() throws Exception {
        answer(Map.of(ClanMembership.CLAN, "42"));

        assertEquals(OptionalLong.of(42), memberships.clanOf(player));

        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).request(anyString(), body.capture(), eq(Duration.ofSeconds(2)));
        assertEquals(Map.of(ClanMembership.PLAYER, player.toString(), ClanMembership.REALM, "network"),
                codec.decode(body.getValue()).getPayload());
    }

    @Test
    void anAnswerWithoutAClanMeansNoClan() throws Exception {
        answer(Map.of());

        assertEquals(OptionalLong.empty(), memberships.clanOf(player));
    }

    @Test
    void noAnswerIsUnknown() throws Exception {
        when(connection.request(anyString(), any(byte[].class), any(Duration.class))).thenReturn(null);

        assertThrows(MembershipUnknownException.class, () -> memberships.clanOf(player));
    }

    @Test
    void anUnreadableAnswerIsUnknown() throws Exception {
        final Message reply = mock(Message.class);
        when(reply.getData()).thenReturn("garbage".getBytes(StandardCharsets.UTF_8));
        when(connection.request(anyString(), any(byte[].class), any(Duration.class))).thenReturn(reply);

        assertThrows(MembershipUnknownException.class, () -> memberships.clanOf(player));
    }

    @Test
    void aClanThatIsNotANumberIsUnknown() throws Exception {
        answer(Map.of(ClanMembership.CLAN, "the-best-clan"));

        assertThrows(MembershipUnknownException.class, () -> memberships.clanOf(player));
    }

    @Test
    void anInterruptedAskIsUnknownAndKeepsTheInterrupt() throws Exception {
        when(connection.request(anyString(), any(byte[].class), any(Duration.class)))
                .thenThrow(new InterruptedException());

        assertThrows(MembershipUnknownException.class, () -> memberships.clanOf(player));
        assertTrue(Thread.currentThread().isInterrupted());
    }

    private void answer(Map<String, String> payload) throws InterruptedException {
        final Message reply = mock(Message.class);
        when(reply.getData()).thenReturn(codec.encode(new NetworkEnvelope("clan.membership", "clans", "1", true, payload)));
        when(connection.request(anyString(), any(byte[].class), any(Duration.class))).thenReturn(reply);
    }

}
