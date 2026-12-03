package me.mykindos.betterpvp.sessions;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What a proxy calls so one account is only ever on one proxy. Call {@link #login} before letting a player in,
 * {@link #logout} when they leave the network, and {@link #heartbeat} with every account it has every
 * {@link #HEARTBEAT_INTERVAL}.
 */
public class ProxySessions {

    public static final Duration HEARTBEAT_INTERVAL = Duration.ofSeconds(5);

    private final SessionCalls calls;

    /** @param calls calls whose origin is this proxy's name */
    public ProxySessions(@NotNull SessionCalls calls) {
        this.calls = calls;
    }

    /** Completes true when the account may join through this proxy, false while another live proxy has it. */
    public @NotNull CompletableFuture<Boolean> login(@NotNull UUID player, @NotNull String name,
                                                     @NotNull Duration timeout) {
        return calls.ask(SessionProtocol.LOGIN, Map.of(SessionProtocol.PLAYER, player.toString(),
                        SessionProtocol.NAME, name, SessionProtocol.PROXY, calls.origin()), timeout)
                .thenApply(answer -> SessionProtocol.ACCEPTED.equals(answer.get(SessionProtocol.RESULT)));
    }

    /** Completes once the account is free to log in through another proxy. */
    public @NotNull CompletableFuture<Void> logout(@NotNull UUID player, @NotNull Duration timeout) {
        return calls.ask(SessionProtocol.LOGOUT, Map.of(SessionProtocol.PLAYER, player.toString(),
                        SessionProtocol.PROXY, calls.origin()), timeout)
                .thenAccept(answer -> {
                });
    }

    /** Tells the service which server the account is now connected to through this proxy. */
    public void connected(@NotNull UUID player, @NotNull String server) {
        calls.tell(SessionProtocol.CONNECTED, Map.of(SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.PROXY, calls.origin(), SessionProtocol.SERVER, server));
    }

    /**
     * Says this proxy is up and has exactly these accounts, so a restarted service learns them again.
     *
     * @param names   every account on this proxy, by name
     * @param servers the server each account is connected to, where it has one
     */
    public void heartbeat(@NotNull Map<UUID, String> names, @NotNull Map<UUID, String> servers) {
        final List<PlayerWhereabouts> players = names.entrySet().stream()
                .map(account -> new PlayerWhereabouts(account.getKey(), account.getValue(), calls.origin(),
                        servers.get(account.getKey())))
                .toList();
        calls.tell(SessionProtocol.PROXY_HEARTBEAT, Map.of(SessionProtocol.PROXY, calls.origin(),
                SessionProtocol.PLAYERS, PlayerWhereabouts.encode(players)));
    }
}
