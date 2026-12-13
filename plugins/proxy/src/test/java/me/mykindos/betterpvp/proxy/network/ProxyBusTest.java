package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.proxy.ConnectionRequestBuilder;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import io.nats.client.MessageHandler;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.TransferMessages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The proxy's side of the bus with NATS mocked, the transfers it carries out, and how it leaves the load balancer. */
class ProxyBusTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection connection = mock(Connection.class);
    private final Dispatcher dispatcher = mock(Dispatcher.class);
    private final Logger logger = mock(Logger.class);
    private final ProxyBus bus;

    ProxyBusTest() {
        when(connection.createDispatcher(any())).thenReturn(dispatcher);
        bus = new ProxyBus(connection, "bpvp", "proxy-0", logger);
    }

    @Test
    void aPublishIsAnEnvelopeSignedWithTheProxysName() throws IOException {
        bus.publish("server.join", Map.of("player", "Steve"));

        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(connection).publish(eq("bpvp.bus.server.join"), body.capture());
        final NetworkEnvelope envelope = codec.decode(body.getValue());
        assertEquals("proxy-0", envelope.getOrigin());
        assertFalse(envelope.isReply());
        assertEquals(Map.of("player", "Steve"), envelope.getPayload());
        assertEquals("proxy-0", bus.origin());
    }

    @Test
    void anAnswerIsItsPayloadAndAnUnreadableAnswerFails() {
        final Message answer = mock(Message.class);
        when(answer.getData()).thenReturn(codec.encode(new NetworkEnvelope("placement.join", "placement", "1", true,
                Map.of("server", "spawn-1"))));
        final Message garbage = mock(Message.class);
        when(garbage.getData()).thenReturn("garbage".getBytes(StandardCharsets.UTF_8));
        when(connection.requestWithTimeout(eq("bpvp.bus.placement.join"), any(byte[].class), eq(Duration.ofSeconds(1))))
                .thenReturn(CompletableFuture.completedFuture(answer), CompletableFuture.completedFuture(garbage));

        assertEquals(Map.of("server", "spawn-1"), bus.ask("placement.join", Map.of(), Duration.ofSeconds(1)).join());
        assertThrows(CompletionException.class, () -> bus.ask("placement.join", Map.of(), Duration.ofSeconds(1)).join());
    }

    @Test
    void aSubscriptionHearsPlainMessagesOnlyAndSurvivesUnreadableOnes() throws InterruptedException {
        final List<String> heard = new ArrayList<>();
        bus.subscribe("proxy.transfer", (topic, payload) -> heard.add(topic + " " + payload.get("player")));
        final ArgumentCaptor<MessageHandler> handler = ArgumentCaptor.forClass(MessageHandler.class);
        verify(dispatcher).subscribe(eq("bpvp.bus.proxy.transfer"), handler.capture());

        handler.getValue().onMessage(message(new NetworkEnvelope("proxy.transfer", "camp-1", null, false,
                Map.of("player", "a"))));
        handler.getValue().onMessage(message(new NetworkEnvelope("proxy.transfer", "camp-1", "2", true,
                Map.of("player", "b"))));
        final Message unreadable = mock(Message.class);
        when(unreadable.getData()).thenReturn("garbage".getBytes(StandardCharsets.UTF_8));
        handler.getValue().onMessage(unreadable);

        assertEquals(List.of("proxy.transfer a"), heard);
        verify(logger).warn(anyString(), any(), any(Exception.class));
    }

    @Test
    void connectedFlushedAndClosedFollowTheConnection() throws Exception {
        when(connection.getStatus()).thenReturn(Connection.Status.CONNECTED);
        assertTrue(bus.isConnected());
        doThrow(new IllegalStateException("closed")).when(connection).flush(any());
        bus.flush(Duration.ofSeconds(1));
        verify(logger).warn(eq("Could not flush to NATS"), any(Exception.class));

        bus.close();
        verify(connection).closeDispatcher(dispatcher);

        when(connection.getStatus()).thenReturn(Connection.Status.CLOSED);
        assertFalse(bus.isConnected());
        final Connection closed = mock(Connection.class);
        when(closed.getStatus()).thenReturn(Connection.Status.CLOSED);
        new ProxyBus(closed, "bpvp", "proxy-0", logger).close();
        verify(closed, never()).closeDispatcher(any());
    }

    @Test
    void aTransferSendsAPlayerOnThisProxyToTheServerAskedFor() {
        final ProxyServer proxy = mock(ProxyServer.class);
        final Player player = mock(Player.class);
        final RegisteredServer camp = mock(RegisteredServer.class);
        final ConnectionRequestBuilder request = mock(ConnectionRequestBuilder.class);
        final UUID here = UUID.randomUUID();
        when(proxy.getPlayer(any(UUID.class))).thenReturn(Optional.empty());
        when(proxy.getPlayer(here)).thenReturn(Optional.of(player));
        when(proxy.getServer(anyString())).thenReturn(Optional.empty());
        when(proxy.getServer("camp-2")).thenReturn(Optional.of(camp));
        when(player.createConnectionRequest(camp)).thenReturn(request);
        final ProxyBus transfers = mock(ProxyBus.class);
        new TransferRequests(proxy, logger).listen(transfers);
        @SuppressWarnings("unchecked") final ArgumentCaptor<BiConsumer<String, Map<String, String>>> handler =
                ArgumentCaptor.forClass(BiConsumer.class);
        verify(transfers).subscribe(eq(TransferMessages.TRANSFER), handler.capture());

        handler.getValue().accept(TransferMessages.TRANSFER, Map.of(TransferMessages.PLAYER, "not-a-uuid"));
        handler.getValue().accept(TransferMessages.TRANSFER, Map.of(TransferMessages.PLAYER, UUID.randomUUID().toString(),
                TransferMessages.SERVER, "camp-2"));
        handler.getValue().accept(TransferMessages.TRANSFER, Map.of(TransferMessages.PLAYER, here.toString(),
                TransferMessages.SERVER, "camp-9"));
        verify(player, never()).createConnectionRequest(any());

        handler.getValue().accept(TransferMessages.TRANSFER, Map.of(TransferMessages.PLAYER, here.toString(),
                TransferMessages.SERVER, "camp-2"));
        verify(request).fireAndForget();
    }

    @Test
    void leavingTheLoadBalancerCreatesTheLockOnceAndOnlyWarnsWhenItCannot(@TempDir Path folder) {
        final Path lock = folder.resolve("drain-lock");
        final ServiceExit exit = ServiceExit.lockFile(lock, logger);

        exit.leave();
        exit.leave();
        assertTrue(Files.exists(lock));

        ServiceExit.lockFile(folder.resolve("missing").resolve("drain-lock"), logger).leave();
        verify(logger).warn(anyString(), any(Object.class), any(IOException.class));
    }

    private Message message(NetworkEnvelope envelope) {
        final Message message = mock(Message.class);
        when(message.getData()).thenReturn(codec.encode(envelope));
        return message;
    }
}
