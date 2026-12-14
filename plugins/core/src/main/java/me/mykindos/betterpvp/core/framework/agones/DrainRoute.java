package me.mykindos.betterpvp.core.framework.agones;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Where a draining server sends the players that no site moved with it.
 * <p>
 * Players keep their role: a spawn or resource server sends them to another server of its role, and a dungeon or
 * event server to a resource server. A camp server sends each player where they would land joining the network, which
 * Placement records an arrival for, and so does any server that finds no server of the role. Anyone still without a
 * server is kicked as {@link ServerKicks#CLOSING}, which the proxy answers by moving them on.
 */
@Singleton
public class DrainRoute {

    private final Core core;
    private final SiteHosts hosts;
    private final PlayerTransfer transfers;
    private final ServerRole role;

    @Inject
    DrainRoute(@NotNull Core core, @NotNull SiteHosts hosts, @NotNull PlayerTransfer transfers,
               @NotNull RoleGate roles) {
        this.core = core;
        this.hosts = hosts;
        this.transfers = transfers;
        this.role = roles.getRole();
    }

    /** Sends the players on. Completes once every move has been asked for. */
    public @NotNull CompletableFuture<Void> sendOn(@NotNull List<Player> players) {
        if (players.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        final String here = Core.getCurrentRealm().getServer().getName();
        final CompletableFuture<Optional<String>> sameRole = switch (role) {
            case SPAWN, RESOURCE -> hosts.hostForRole(role.getId(), here);
            case DUNGEON, EVENT -> hosts.hostForRole(ServerRole.RESOURCE.getId(), here);
            case CAMP, ALL -> CompletableFuture.completedFuture(Optional.empty());
        };

        return sameRole
                .exceptionally(failure -> Optional.empty())
                .thenCompose(server -> isElsewhere(server, here)
                        ? transfers.transferAll(stillOnline(players), server.get()).thenAccept(sent -> { })
                        : CompletableFuture.allOf(stillOnline(players).stream()
                        .map(player -> sendHome(player, here))
                        .toArray(CompletableFuture[]::new)));
    }

    /**
     * Kicks the player marked {@link ServerKicks#CLOSING}, so the proxy moves them on, with the usual message as its
     * fallback. Paper's own shutdown kick reads as deliberate to the proxy, which would disconnect them. Main thread.
     */
    public static void kickAsClosing(@NotNull Player player) {
        final Component message = GlobalTranslator.render(Translations.component("core.server.draining"), player.locale());
        player.kick(Component.translatable(ServerKicks.CLOSING, PlainTextComponentSerializer.plainText().serialize(message)),
                PlayerKickEvent.Cause.PLUGIN);
    }

    private @NotNull CompletableFuture<Void> sendHome(@NotNull Player player, @NotNull String here) {
        return hosts.homeFor(player.getUniqueId(), here)
                .exceptionally(failure -> Optional.empty())
                .thenCompose(server -> {
                    if (isElsewhere(server, here)) {
                        return transfers.transfer(player, server.get()).thenAccept(sent -> { });
                    }
                    UtilServer.runTask(core, () -> {
                        if (player.isOnline()) {
                            kickAsClosing(player);
                        }
                    });
                    return CompletableFuture.completedFuture(null);
                });
    }

    private static boolean isElsewhere(@NotNull Optional<String> server, @NotNull String here) {
        return server.isPresent() && !server.get().equals(here);
    }

    private static @NotNull List<Player> stillOnline(@NotNull List<Player> players) {
        return players.stream().filter(Player::isOnline).toList();
    }
}
