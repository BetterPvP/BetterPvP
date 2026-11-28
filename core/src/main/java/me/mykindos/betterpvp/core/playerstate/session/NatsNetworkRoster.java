package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import me.mykindos.betterpvp.sessions.SessionCalls;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** The roster the sessions service keeps from every proxy's logins and every server's leases. */
public class NatsNetworkRoster implements NetworkRoster {

    private final SessionCalls calls;
    private final Duration timeout;

    public NatsNetworkRoster(@NotNull SessionCalls calls, @NotNull Duration timeout) {
        this.calls = calls;
        this.timeout = timeout;
    }

    @Override
    public @NotNull CompletableFuture<List<PlayerWhereabouts>> online() {
        return calls.ask(SessionProtocol.ONLINE, Map.of(), timeout)
                .thenApply(answer -> PlayerWhereabouts.decode(answer.getOrDefault(SessionProtocol.PLAYERS, "")));
    }
}
