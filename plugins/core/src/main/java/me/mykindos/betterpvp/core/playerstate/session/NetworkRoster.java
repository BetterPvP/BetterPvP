package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Everyone online across the network, with the proxy and server each of them is on. */
public interface NetworkRoster {

    /** Completes exceptionally when the network cannot be asked. */
    @NotNull CompletableFuture<List<PlayerWhereabouts>> online();
}
