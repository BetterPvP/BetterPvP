package me.mykindos.betterpvp.core.framework.net;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("The bus of a server that is the whole network")
class LocalMessageBusTest {

    private final LocalMessageBus bus = new LocalMessageBus(() -> "all");

    @AfterEach
    void close() {
        bus.close();
    }

    @Test
    @DisplayName("hands a publish to this server's own handlers, signed by this server, off the caller's thread")
    void publishReachesOwnHandlers() throws Exception {
        final CompletableFuture<BusMessage> received = new CompletableFuture<>();
        final Thread caller = Thread.currentThread();
        bus.subscribe("chat.clan", message -> {
            assertNotEquals(caller, Thread.currentThread());
            received.complete(message);
        });

        bus.publish(BusMessage.of("chat.clan", Map.of("text", "hello", "net.reply", "true")));

        final BusMessage message = received.get(2, TimeUnit.SECONDS);
        assertEquals("all", message.getOrigin());
        assertEquals(Optional.of("hello"), message.get("text"));
        assertFalse(message.get("net.reply").isPresent(), "reserved keys are stripped as on any other bus");
    }

    @Test
    @DisplayName("answers a request from this server's own responders")
    void requestIsAnsweredLocally() throws Exception {
        bus.answer("leaderboard.query", question -> Optional.of(question.replyWith(Map.of("top", "Rey"))));
        bus.answer("leaderboard.query", question -> Optional.empty());

        final List<BusMessage> replies = bus.request(BusMessage.of("leaderboard.query", Map.of()), Duration.ofSeconds(1))
                .get(2, TimeUnit.SECONDS);

        assertEquals(1, replies.size());
        assertEquals(Optional.of("Rey"), replies.get(0).get("top"));
    }

    @Test
    @DisplayName("is available until it is closed")
    void availableUntilClosed() {
        assertTrue(bus.isAvailable());
        bus.close();
        assertFalse(bus.isAvailable());
    }
}
