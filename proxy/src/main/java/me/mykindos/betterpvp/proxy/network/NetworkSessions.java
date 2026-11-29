package me.mykindos.betterpvp.proxy.network;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Binds an account to this proxy for as long as it is connected, so it is never on two proxies at once.
 * <p>
 * A login that completes exceptionally means nobody could be asked, and the player is turned away.
 */
public interface NetworkSessions {

    /** Completes true when the account may join through this proxy, false while another proxy has it. */
    CompletableFuture<Boolean> login(UUID player, String name);

    /** Frees the account for other proxies. */
    CompletableFuture<Void> logout(UUID player);

    /** Says which server the account is now connected to. */
    void connected(UUID player, String server);

    /**
     * Says this proxy is still up and has exactly these accounts, so they stay bound to it.
     *
     * @param names   every account on this proxy, by name
     * @param servers the server each account is connected to, where it has one
     */
    void heartbeat(Map<UUID, String> names, Map<UUID, String> servers);
}
