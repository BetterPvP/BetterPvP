package me.mykindos.betterpvp.core.playerstate.session;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Writes whatever this server still holds unsaved for a player, so the next server reads it. */
@FunctionalInterface
public interface PlayerDataFlush {

    /** Completes once everything queued for the player before the call is in the database. */
    @NotNull CompletableFuture<Void> flush(@NotNull UUID player);

    /**
     * Called once this server owns the player under {@code epoch}, before they are let in. The last owner has written
     * everything by then, so this is the moment to read the player's data again.
     */
    default @NotNull CompletableFuture<Void> arrived(@NotNull UUID player, long epoch) {
        return CompletableFuture.completedFuture(null);
    }

    /** Called once this server has given up the player it held under {@code epoch}. */
    default void released(@NotNull UUID player, long epoch) {
    }
}
