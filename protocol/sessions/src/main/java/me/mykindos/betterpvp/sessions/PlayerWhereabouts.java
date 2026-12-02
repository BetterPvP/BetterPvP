package me.mykindos.betterpvp.sessions;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Where one online player is: the proxy they came in through and the server that holds them, which is
 * {@code null} while they move between servers.
 */
@Value
public class PlayerWhereabouts {

    @NotNull UUID player;
    @NotNull String name;
    @NotNull String proxy;
    @Nullable String server;

    /**
     * One player per {@code ;}, as {@code uuid,name,proxy,server} with an empty server while they have none. Names,
     * proxies and servers never hold either separator.
     */
    public static @NotNull String encode(@NotNull List<PlayerWhereabouts> players) {
        final StringBuilder encoded = new StringBuilder();
        for (PlayerWhereabouts entry : players) {
            if (!encoded.isEmpty()) {
                encoded.append(';');
            }
            encoded.append(entry.player).append(',').append(entry.name).append(',').append(entry.proxy).append(',')
                    .append(entry.server == null ? "" : entry.server);
        }
        return encoded.toString();
    }

    public static @NotNull List<PlayerWhereabouts> decode(@NotNull String encoded) {
        final List<PlayerWhereabouts> players = new ArrayList<>();
        if (encoded.isBlank()) {
            return players;
        }
        for (String entry : encoded.split(";")) {
            final String[] fields = entry.split(",", -1);
            players.add(new PlayerWhereabouts(UUID.fromString(fields[0]), fields[1], fields[2],
                    fields[3].isEmpty() ? null : fields[3]));
        }
        return players;
    }
}
