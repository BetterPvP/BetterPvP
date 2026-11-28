package me.mykindos.betterpvp.core.playerstate.session;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Finds everyone on the network and names their server by its label, such as {@code camp-1}. */
@Singleton
@CustomLog
public class PlayerLocator {

    private final NetworkRoster roster;
    private final NetworkLayer network;

    @Inject
    public PlayerLocator(@NotNull NetworkRoster roster, @NotNull NetworkLayer network) {
        this.roster = roster;
        this.network = network;
    }

    /** Completes off the main thread, and exceptionally when the network cannot be asked. */
    public @NotNull CompletableFuture<List<LocatedPlayer>> locate() {
        return roster.online().thenApplyAsync(online -> {
            final Map<String, String> labels = labels();
            return online.stream()
                    .map(entry -> new LocatedPlayer(entry, entry.getServer() == null
                            ? null
                            : labels.getOrDefault(entry.getServer(), entry.getServer())))
                    .toList();
        });
    }

    /** A server whose label cannot be read shows its own name. */
    private @NotNull Map<String, String> labels() {
        try {
            return network.labels().labelsByServer();
        } catch (IOException exception) {
            log.warn("Could not read the server labels, showing server names", exception).submit();
            return Map.of();
        }
    }

    /** A player and the label of the server holding them, {@code null} while they move between servers. */
    @Value
    public static class LocatedPlayer {
        @NotNull PlayerWhereabouts whereabouts;
        @Nullable String label;
    }
}
