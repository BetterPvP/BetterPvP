package me.mykindos.betterpvp.sessions;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import io.nats.client.MessageHandler;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Calls go to the topic's bus subject as envelopes from this server, and answers come back as their payload. */
class SessionCallsTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection connection = mock(Connection.class);
    private final SessionCalls calls = new SessionCalls(connection, "bpvp", "camp-3");

    @Test
    void anAnswerComesBackAsItsPayload() throws Exception {
        answerWith(codec.encode(new NetworkEnvelope(SessionProtocol.CLAIM, "sessions", "1", true,
                Map.of(SessionProtocol.RESULT, SessionProtocol.GRANTED))));

        final Map<String, String> answer = calls.ask(SessionProtocol.CLAIM, Map.of(SessionProtocol.PLAYER, "p"),
                Duration.ofSeconds(1)).join();

        assertEquals(Map.of(SessionProtocol.RESULT, SessionProtocol.GRANTED), answer);
        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).requestWithTimeout(eq("bpvp.bus.session.claim"), body.capture(), eq(Duration.ofSeconds(1)));
        final NetworkEnvelope request = codec.decode(body.getValue());
        assertEquals("camp-3", request.getOrigin());
        assertEquals(Map.of(SessionProtocol.PLAYER, "p"), request.getPayload());
    }

    @Test
    void anAnswerThatIsNotAnEnvelopeFailsTheCall() {
        answerWith("garbage".getBytes(StandardCharsets.UTF_8));

        final CompletionException failure = assertThrows(CompletionException.class,
                () -> calls.ask(SessionProtocol.CLAIM, Map.of(), Duration.ofSeconds(1)).join());
        assertInstanceOf(UncheckedIOException.class, failure.getCause());
    }

    @Test
    void noAnswerInTimeFailsTheCall() {
        when(connection.requestWithTimeout(anyString(), any(byte[].class), any(Duration.class)))
                .thenReturn(CompletableFuture.failedFuture(new TimeoutException()));

        assertThrows(CompletionException.class,
                () -> calls.ask(SessionProtocol.RELEASE, Map.of(), Duration.ofSeconds(1)).join());
    }

    @Test
    void aToldMessageCarriesNoCorrelation() throws Exception {
        calls.tell(SessionProtocol.WANTED, Map.of(SessionProtocol.HOLDER, "spawn-1"));

        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).publish(eq("bpvp.bus.session.wanted"), body.capture());
        final NetworkEnvelope told = codec.decode(body.getValue());
        assertEquals(SessionProtocol.WANTED, told.getTopic());
        assertEquals("camp-3", told.getOrigin());
        assertNull(told.getCorrelationId());
        assertEquals(Map.of(SessionProtocol.HOLDER, "spawn-1"), told.getPayload());
    }

    @Test
    void aListenerHearsEachSessionMessageAndSkipsTheRest() throws InterruptedException {
        final Dispatcher dispatcher = mock(Dispatcher.class);
        final ArgumentCaptor<MessageHandler> handler = ArgumentCaptor.forClass(MessageHandler.class);
        when(connection.createDispatcher(handler.capture())).thenReturn(dispatcher);
        final List<Map<String, String>> heard = new ArrayList<>();

        calls.listen(SessionProtocol.WANTED, heard::add);
        verify(dispatcher).subscribe("bpvp.bus.session.wanted");

        handler.getValue().onMessage(message(codec.encode(new NetworkEnvelope(SessionProtocol.WANTED, "camp-1", null,
                false, Map.of(SessionProtocol.SERVER, "camp-1"))), "bpvp.bus.session.wanted"));
        handler.getValue().onMessage(message("not a session message".getBytes(StandardCharsets.UTF_8), "bpvp.bus.session.wanted"));

        assertEquals(List.of(Map.of(SessionProtocol.SERVER, "camp-1")), heard);
    }

    @Test
    void theOriginIsThisServer() {
        assertEquals("camp-3", calls.origin());
    }

    private void answerWith(byte[] data) {
        final Message reply = message(data, "_INBOX.1");
        when(connection.requestWithTimeout(anyString(), any(byte[].class), any(Duration.class)))
                .thenReturn(CompletableFuture.completedFuture(reply));
    }

    private static Message message(byte[] data, String subject) {
        final Message message = mock(Message.class);
        when(message.getData()).thenReturn(data);
        when(message.getSubject()).thenReturn(subject);
        return message;
    }

}
