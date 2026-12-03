package me.mykindos.betterpvp.core.framework.net;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Moves a player from this server to another one.
 * <p>
 * Separate from {@link MessageBus} because a network can carry messages one way and move players another. A proxy
 * network moves them by asking the proxy, and something else may hand them a new address or route them through a
 * queue, none of which the caller should have to know.
 */
public interface PlayerTransfer {

    /**
     * Sends one player to {@code server}.
     * <p>
     * Completing does not mean they arrived. It means the request was made, since a player leaving this server stops
     * being observable from it, and nothing here can wait for a landing it will never see.
     */
    @NotNull CompletableFuture<Boolean> transfer(@NotNull Player traveller, @NotNull String server);

    /**
     * Sends a player who may be on any server to {@code server}. A network that cannot reach players on other servers
     * sends nobody.
     */
    default @NotNull CompletableFuture<Boolean> transfer(@NotNull UUID traveller, @NotNull String server) {
        return CompletableFuture.completedFuture(false);
    }

    /**
     * Sends several, which for most networks is the same request repeated. Answers true only when every one of them
     * was sent, so a caller never treats a party as gone while some of it is still here.
     */
    default @NotNull CompletableFuture<Boolean> transferAll(@NotNull Collection<Player> travellers,
                                                            @NotNull String server) {
        final List<CompletableFuture<Boolean>> sent = travellers.stream()
                .map(traveller -> transfer(traveller, server))
                .toList();

        return CompletableFuture.allOf(sent.toArray(CompletableFuture[]::new))
                .thenApply(ignored -> !sent.isEmpty() && sent.stream().allMatch(each -> Boolean.TRUE.equals(each.join())));
    }

    /** Whether a transfer requested right now would go anywhere. */
    boolean isAvailable();
}
