package me.mykindos.betterpvp.core.playerstate.session;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

/** Every feature that keeps unsaved player data, written together before the player is let go. */
@Singleton
public class PlayerDataFlushes implements PlayerDataFlush {

    private final List<PlayerDataFlush> flushes = new CopyOnWriteArrayList<>();

    @Inject
    PlayerDataFlushes() {
    }

    public void register(@NotNull PlayerDataFlush flush) {
        flushes.add(flush);
    }

    @Override
    public @NotNull CompletableFuture<Void> flush(@NotNull UUID player) {
        return CompletableFuture.allOf(flushes.stream()
                .map(flush -> flush.flush(player))
                .toArray(CompletableFuture[]::new));
    }

    @Override
    public @NotNull CompletableFuture<Void> arrived(@NotNull UUID player, long epoch) {
        return CompletableFuture.allOf(flushes.stream()
                .map(flush -> flush.arrived(player, epoch))
                .toArray(CompletableFuture[]::new));
    }

    @Override
    public void released(@NotNull UUID player, long epoch) {
        flushes.forEach(flush -> flush.released(player, epoch));
    }
}
