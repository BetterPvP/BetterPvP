package me.mykindos.betterpvp.core.playerstate.session;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Writes whatever this server still holds unsaved for a player, so the next server reads it. */
@FunctionalInterface
public interface PlayerDataFlush {

    /** Completes once everything queued for the player before the call is in the database. */
    @NotNull CompletableFuture<Void> flush(@NotNull UUID player);
}
