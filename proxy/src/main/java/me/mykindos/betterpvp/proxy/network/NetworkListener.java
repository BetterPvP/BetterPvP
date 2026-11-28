package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.ResultedEvent;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Velocity's side of {@link NetworkLogins} and {@link FirstServers}.
 * <p>
 * Every server a player is put on comes from Placement. Velocity's own fallback is never used, since it names a
 * placeholder the cluster has no server for.
 */
public class NetworkListener {

    private final ProxyServer proxy;
    private final NetworkLogins logins;
    private final FirstServers firstServers;
    private final Logger logger;

    public NetworkListener(ProxyServer proxy, NetworkLogins logins, FirstServers firstServers, Logger logger) {
        this.proxy = proxy;
        this.logins = logins;
        this.firstServers = firstServers;
        this.logger = logger;
    }

    @Subscribe
    public EventTask onLogin(LoginEvent event) {
        final Player player = event.getPlayer();
        return EventTask.resumeWhenComplete(logins.login(player.getUniqueId(), player.getUsername())
                .thenAccept(verdict -> {
                    switch (verdict) {
                        case ACCEPTED -> {
                        }
                        case ONLINE_ELSEWHERE -> event.setResult(ResultedEvent.ComponentResult.denied(
                                Component.translatable("proxy.network.online-elsewhere")));
                        case UNAVAILABLE -> event.setResult(ResultedEvent.ComponentResult.denied(
                                Component.translatable("proxy.network.unavailable")));
                    }
                }));
    }

    /** Puts a joining player on the server Placement picks, or turns them away when it has none. */
    @Subscribe
    public EventTask onChooseInitialServer(PlayerChooseInitialServerEvent event) {
        final Player player = event.getPlayer();
        return EventTask.resumeWhenComplete(registered(player).thenAccept(server -> server.ifPresentOrElse(
                event::setInitialServer,
                () -> player.disconnect(Component.translatable("proxy.network.unavailable")))));
    }

    /** Moves a player kicked off a server to the one Placement picks next, or disconnects them with the reason. */
    @Subscribe
    public EventTask onKicked(KickedFromServerEvent event) {
        final Player player = event.getPlayer();
        final Component reason = event.getServerKickReason()
                .orElseGet(() -> Component.translatable("proxy.network.unavailable"));
        if (event.kickedDuringServerConnect() && player.getCurrentServer().isPresent()) {
            // A failed move leaves them where they were.
            event.setResult(KickedFromServerEvent.Notify.create(reason));
            return null;
        }

        return EventTask.resumeWhenComplete(registered(player).thenAccept(server -> event.setResult(server
                .filter(next -> !next.equals(event.getServer()))
                .<KickedFromServerEvent.ServerKickResult>map(next -> KickedFromServerEvent.RedirectPlayer.create(next))
                .orElseGet(() -> KickedFromServerEvent.DisconnectPlayer.create(reason)))));
    }

    private CompletableFuture<Optional<RegisteredServer>> registered(Player player) {
        return firstServers.serverFor(player.getUniqueId()).thenApply(name -> {
            final Optional<RegisteredServer> server = name.flatMap(proxy::getServer);
            if (name.isPresent() && server.isEmpty()) {
                logger.warn("Placement chose {} for {}, which this proxy has not registered", name.get(),
                        player.getUsername());
            }
            return server;
        });
    }

    @Subscribe
    public EventTask onDisconnect(DisconnectEvent event) {
        return EventTask.resumeWhenComplete(logins.logout(event.getPlayer().getUniqueId()));
    }
}
