package me.mykindos.betterpvp.core.playerstate.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A player's writes")
class PlayerWriteChainTest {

    private final PlayerWriteChain chain = new PlayerWriteChain();
    private final UUID player = UUID.randomUUID();

    @Test
    @DisplayName("start one after another, even when an earlier one fails")
    void runInOrder() {
        final List<String> started = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> first = new CompletableFuture<>();
        chain.then(player, () -> {
            started.add("first");
            return first;
        });
        final CompletableFuture<Void> second = chain.then(player, () -> {
            started.add("second");
            return CompletableFuture.completedFuture(null);
        });

        assertEquals(List.of("first"), started);
        first.completeExceptionally(new IllegalStateException("database down"));
        second.join();
        assertEquals(List.of("first", "second"), started);
    }

    @Test
    @DisplayName("can be waited for by a reader, without holding up another player")
    void settledWaitsForWritesAlreadyStarted() {
        final CompletableFuture<Void> write = new CompletableFuture<>();
        chain.then(player, () -> write);

        final CompletableFuture<Void> settled = chain.settled(player);
        assertFalse(settled.isDone());
        assertTrue(chain.settled(UUID.randomUUID()).isDone());

        write.complete(null);
        assertTrue(settled.isDone());
    }
}
