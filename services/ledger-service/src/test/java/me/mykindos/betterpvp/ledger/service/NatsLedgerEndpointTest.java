package me.mykindos.betterpvp.ledger.service;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import io.nats.client.MessageHandler;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The endpoint answers every request that asks for an answer, and skips what it cannot read. */
class NatsLedgerEndpointTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection connection = mock(Connection.class);
    private final Dispatcher dispatcher = mock(Dispatcher.class);
    private final ArgumentCaptor<MessageHandler> handler = ArgumentCaptor.forClass(MessageHandler.class);
    private final ExecutorService workers = Executors.newSingleThreadExecutor();

    @BeforeEach
    void setUp() {
        when(connection.createDispatcher(handler.capture())).thenReturn(dispatcher);
        new NatsLedgerEndpoint(connection, "bpvp", new LedgerRequests(mock(LedgerStore.class)), workers).start();
    }

    @Test
    void itListensToBothTopicsAsOneQueueGroup() {
        verify(dispatcher).subscribe("bpvp.bus.ledger.post", "ledger");
        verify(dispatcher).subscribe("bpvp.bus.ledger.open", "ledger");
    }

    @Test
    void aRequestIsAnsweredOnItsReplySubject() throws Exception {
        deliver(codec.encode(new NetworkEnvelope("weird.topic", "camp-1", "c-1", false, Map.of())), "_INBOX.1");

        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).publish(eq("_INBOX.1"), body.capture());
        final NetworkEnvelope reply = codec.decode(body.getValue());
        assertTrue(reply.isReply());
        assertEquals("c-1", reply.getCorrelationId());
        assertEquals(LedgerStatus.INVALID, LedgerProtocol.decodeReceipt(reply.getPayload()).getStatus());
    }

    @Test
    void aMessageThatWantsNoAnswerGetsNone() throws Exception {
        deliver(codec.encode(new NetworkEnvelope(LedgerProtocol.POST, "camp-1", null, false, Map.of())), null);

        verify(connection, never()).publish(anyString(), any(byte[].class));
    }

    @Test
    void anUnreadableRequestIsDroppedWithoutAnAnswer() throws Exception {
        deliver("garbage".getBytes(StandardCharsets.UTF_8), "_INBOX.2");

        verify(connection, never()).publish(anyString(), any(byte[].class));
    }

    private void deliver(byte[] data, String replyTo) throws InterruptedException {
        final Message message = mock(Message.class);
        when(message.getData()).thenReturn(data);
        when(message.getReplyTo()).thenReturn(replyTo);
        when(message.getSubject()).thenReturn("bpvp.bus.ledger.post");
        handler.getValue().onMessage(message);
        // Requests are answered on the workers, so wait for them before looking at what was sent
        workers.shutdown();
        assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
    }

}
