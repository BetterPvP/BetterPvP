package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** A network of one server, whose players are all on it. Their proxy is not known, so it reads {@code local}. */
public class LocalNetworkRoster implements NetworkRoster {

    @Override
    public @NotNull CompletableFuture<List<PlayerWhereabouts>> online() {
        final String server = Core.getCurrentRealm().getServer().getName();
        final List<PlayerWhereabouts> online = Bukkit.getOnlinePlayers().stream()
                .map(player -> whereabouts(player, server))
                .toList();
        return CompletableFuture.completedFuture(online);
    }

    private static @NotNull PlayerWhereabouts whereabouts(@NotNull Player player, @NotNull String server) {
        return new PlayerWhereabouts(player.getUniqueId(), player.getName(), "local", server);
    }
}
