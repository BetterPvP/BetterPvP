package me.mykindos.betterpvp.core.playerstate.session;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Runs one player's writes one after another, so a write started later never completes before an earlier one and a
 * read can wait for every write already started.
 */
public class PlayerWriteChain {

    private final Map<UUID, CompletableFuture<Void>> running = new ConcurrentHashMap<>();

    /** Starts {@code write} once the player's previous write has finished, whether or not it failed. */
    public @NotNull CompletableFuture<Void> then(@NotNull UUID player, @NotNull Supplier<CompletableFuture<Void>> write) {
        final CompletableFuture<Void> next = running.compute(player, (id, previous) ->
                settled(previous).thenCompose(ignored -> write.get()));
        next.whenComplete((ignored, failure) -> running.remove(player, next));
        return next;
    }

    /** Completes once every write of the player already started has finished. */
    public @NotNull CompletableFuture<Void> settled(@NotNull UUID player) {
        return settled(running.get(player));
    }

    private static @NotNull CompletableFuture<Void> settled(@Nullable CompletableFuture<Void> previous) {
        return previous == null ? CompletableFuture.completedFuture(null) : previous.exceptionally(failure -> null);
    }
}
