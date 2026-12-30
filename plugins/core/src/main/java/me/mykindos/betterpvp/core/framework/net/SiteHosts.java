package me.mykindos.betterpvp.core.framework.net;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Which server should host a site. An owned site gets the one server that holds it, and any other site gets a
 * server for one new instance.
 * <p>
 * Empty means nobody could decide right now, and a caller refuses to send anybody across servers rather than guess.
 * <p>
 * Whatever decides hosts also decides which servers keep running, so it is asked to keep one for staff too.
 */
public interface SiteHosts {

    /**
     * @param asker the server asking, which some implementations choose when nothing else is known
     */
    @NotNull CompletableFuture<Optional<String>> hostFor(@NotNull String siteId, long ownerId, boolean owned,
                                                         @NotNull String asker);

    /** Like {@link #hostFor}, for travellers who can wait where they are while a server starts for them. */
    default @NotNull CompletableFuture<Optional<String>> awaitHostFor(@NotNull String siteId, long ownerId, boolean owned,
                                                                      @NotNull String asker) {
        return hostFor(siteId, ownerId, owned, asker);
    }

    /**
     * Has a server start for a site that travellers have set out for, so it is up when {@link #awaitHostFor} asks for
     * one. Reserves nothing, because they can still turn back. Hosts that start no servers have nothing to do.
     */
    default void prepare(@NotNull String siteId) {
    }

    /**
     * Gives up an owned site this server held, once it has been saved, so it can open somewhere else straight away.
     * Called by a server that is draining, which is then given nothing new. Hosts that never give up an owned site
     * have nothing to release.
     */
    default @NotNull CompletableFuture<Void> release(@NotNull String siteId, long ownerId, @NotNull String server) {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * A server of {@code role} other than {@code asker}, for players a draining server moves who are in no site it can
     * hand on. Hosts that know only sites know no such server.
     */
    default @NotNull CompletableFuture<Optional<String>> hostForRole(@NotNull String role, @NotNull String asker) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    /**
     * Where {@code player} would land if they joined the network now, with their arrival there recorded. Hosts that
     * do not route joins know nowhere.
     */
    default @NotNull CompletableFuture<Optional<String>> homeFor(@NotNull UUID player, @NotNull String asker) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    /**
     * Keeps a server running while staff are on it, so it is never scaled down under them.
     *
     * @return whether the server is running and now kept
     */
    @NotNull CompletableFuture<Boolean> allocate(@NotNull String server);
}
