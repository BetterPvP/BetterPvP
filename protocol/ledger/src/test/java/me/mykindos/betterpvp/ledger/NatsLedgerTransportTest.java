package me.mykindos.betterpvp.ledger;

import io.nats.client.Connection;
import io.nats.client.Message;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The transport always answers, and any trouble on the way reads as the ledger being unavailable. */
class NatsLedgerTransportTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection connection = mock(Connection.class);
    private NatsLedgerTransport transport;

    @BeforeEach
    void setUp() {
        when(connection.getStatus()).thenReturn(Connection.Status.CONNECTED);
        transport = new NatsLedgerTransport(connection, "bpvp", "spawn-1", Duration.ofSeconds(2));
    }

    @Test
    void aReplyIsReadAsTheReceipt() {
        final LedgerReceipt sent = new LedgerReceipt(LedgerStatus.POSTED, Map.of("player:a", 40L), 7);
        answerWith(reply(LedgerProtocol.encode(sent)));

        assertEquals(sent, transport.ask(LedgerProtocol.POST, Map.of("count", "0")).join());
    }

    @Test
    void theRequestCarriesTheTopicOriginAndPayload() throws Exception {
        answerWith(reply(LedgerProtocol.encode(LedgerReceipt.of(LedgerStatus.POSTED))));

        transport.ask(LedgerProtocol.POST, Map.of("count", "0")).join();

        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).requestWithTimeout(anyString(), body.capture(), eq(Duration.ofSeconds(2)));
        final NetworkEnvelope request = codec.decode(body.getValue());
        assertEquals(LedgerProtocol.POST, request.getTopic());
        assertEquals("spawn-1", request.getOrigin());
        assertEquals(Map.of("count", "0"), request.getPayload());
    }

    @Test
    void whileDisconnectedNothingIsSentAndTheLedgerIsUnavailable() {
        when(connection.getStatus()).thenReturn(Connection.Status.DISCONNECTED);

        assertEquals(LedgerStatus.UNAVAILABLE, status());
        verify(connection, never()).requestWithTimeout(anyString(), any(byte[].class), any(Duration.class));
    }

    @Test
    void noAnswerInTimeIsUnavailable() {
        when(connection.requestWithTimeout(anyString(), any(byte[].class), any(Duration.class)))
                .thenReturn(CompletableFuture.failedFuture(new CancellationException("timed out")));

        assertEquals(LedgerStatus.UNAVAILABLE, status());
    }

    @Test
    void aRequestTheConnectionRefusesIsUnavailable() {
        when(connection.requestWithTimeout(anyString(), any(byte[].class), any(Duration.class)))
                .thenThrow(new IllegalStateException("connection closed"));

        assertEquals(LedgerStatus.UNAVAILABLE, status());
    }

    @Test
    void aReplyThatIsNotAnEnvelopeIsUnavailable() {
        answerWith("not json".getBytes(StandardCharsets.UTF_8));

        assertEquals(LedgerStatus.UNAVAILABLE, status());
    }

    @Test
    void aReplyThatIsNotAReceiptIsUnavailable() {
        answerWith(reply(Map.of("status", "MAYBE")));

        assertEquals(LedgerStatus.UNAVAILABLE, status());
    }

    @Test
    void theTransportIsAvailableOnlyWhileConnected() {
        assertTrue(transport.isAvailable());
        when(connection.getStatus()).thenReturn(Connection.Status.RECONNECTING);
        assertFalse(transport.isAvailable());
    }

    private LedgerStatus status() {
        return transport.ask(LedgerProtocol.POST, Map.of()).join().getStatus();
    }

    private byte[] reply(Map<String, String> payload) {
        return codec.encode(new NetworkEnvelope(LedgerProtocol.POST, "ledger", "1", false, payload));
    }

    private void answerWith(byte[] data) {
        final Message reply = mock(Message.class);
        when(reply.getData()).thenReturn(data);
        when(connection.requestWithTimeout(anyString(), any(byte[].class), any(Duration.class)))
                .thenReturn(CompletableFuture.completedFuture(reply));
    }

}
