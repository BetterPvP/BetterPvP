package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Tab completions drawn from the whole network: the server labels currently held and the names of everyone online.
 * <p>
 * Each list is fetched off the main thread from startup and every few seconds after, and completing answers from the
 * last fetch, so it never waits on the network and the first completion already has names.
 */
@Singleton
@BPvPListener
@CustomLog
public class NetworkCompletions implements Listener {

    private final Snapshot labels;
    private final Snapshot players;

    @Inject
    public NetworkCompletions(@NotNull NetworkLayer network, @NotNull NetworkRoster roster) {
        this.labels = new Snapshot("server labels", () -> CompletableFuture.supplyAsync(() -> {
            try {
                return List.copyOf(network.labels().labelsByServer().values());
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }));
        this.players = new Snapshot("online players", () -> roster.online()
                .thenApply(online -> online.stream().map(PlayerWhereabouts::getName).toList()));
    }

    @UpdateEvent(delay = 5_000, isAsync = true)
    public void refresh() {
        labels.refresh();
        players.refresh();
    }

    /** Held server labels starting with {@code prefix}, ignoring case. */
    public @NotNull List<String> labels(@NotNull String prefix) {
        return labels.matching(prefix);
    }

    /** Names of players online anywhere on the network starting with {@code prefix}, ignoring case. */
    public @NotNull List<String> players(@NotNull String prefix) {
        return players.matching(prefix);
    }

    private static final class Snapshot {

        private final String what;
        private final Supplier<CompletableFuture<List<String>>> source;
        private final AtomicBoolean fetching = new AtomicBoolean();
        private volatile List<String> values = List.of();

        private Snapshot(String what, Supplier<CompletableFuture<List<String>>> source) {
            this.what = what;
            this.source = source;
        }

        private List<String> matching(String prefix) {
            final String lower = prefix.toLowerCase(Locale.ROOT);
            return values.stream()
                    .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        }

        private void refresh() {
            if (!fetching.compareAndSet(false, true)) {
                return;
            }

            source.get().whenComplete((fetched, error) -> {
                if (error != null) {
                    log.warn("Could not fetch the {} for tab completion", what, error).submit();
                } else {
                    values = List.copyOf(fetched);
                }
                fetching.set(false);
            });
        }
    }
}
