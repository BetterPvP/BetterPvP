package me.mykindos.betterpvp.core.world.site;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Waiting on what a hand-off writes")
class SiteInstanceHandoffEventTest {

    private final SiteInstanceHandoffEvent event = new SiteInstanceHandoffEvent(new SiteInstance(UUID.randomUUID(),
            SiteKey.of("camp", 7), "camps/7", SiteInstance.State.RELEASING), false);

    @Test
    @DisplayName("one failed write fails the hand-off, once every write has finished")
    void aFailedWriteFailsTheHandoff() {
        final CompletableFuture<Void> slow = new CompletableFuture<>();
        event.waitFor(CompletableFuture.failedFuture(new IllegalStateException("not written")));
        event.waitFor(slow);

        final CompletableFuture<Void> saved = event.whenSaved();
        assertFalse(saved.isDone(), "the other write is still going");

        slow.complete(null);
        assertTrue(saved.isCompletedExceptionally());
    }

    @Test
    @DisplayName("writes that all land let the hand-off go on")
    void writesThatLandLetItGoOn() {
        event.waitFor(CompletableFuture.completedFuture(null));

        final CompletableFuture<Void> saved = event.whenSaved();
        assertTrue(saved.isDone() && !saved.isCompletedExceptionally());
    }
}
