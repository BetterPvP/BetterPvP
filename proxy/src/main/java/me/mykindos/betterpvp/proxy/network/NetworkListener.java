package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.ResultedEvent;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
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

    /**
     * Moves a player off a server that is going away to the one Placement picks next. Any other kick is the server's
     * decision, so the player is disconnected with its reason.
     */
    @Subscribe
    public EventTask onKicked(KickedFromServerEvent event) {
        final Player player = event.getPlayer();
        final Optional<Component> reason = event.getServerKickReason();
        // A failed move leaves them where they were.
        final boolean stays = event.kickedDuringServerConnect() && player.getCurrentServer().isPresent();
        if (!KickReasons.serverIsGoingAway(reason)) {
            event.setResult(stays ? KickedFromServerEvent.Notify.create(reason.get())
                    : KickedFromServerEvent.DisconnectPlayer.create(reason.get()));
            return null;
        }

        final Component unavailable = Component.translatable("proxy.network.unavailable");
        if (stays) {
            event.setResult(KickedFromServerEvent.Notify.create(unavailable));
            return null;
        }
        return EventTask.resumeWhenComplete(registered(player).thenAccept(server -> event.setResult(server
                .filter(next -> !next.equals(event.getServer()))
                .<KickedFromServerEvent.ServerKickResult>map(KickedFromServerEvent.RedirectPlayer::create)
                .orElseGet(() -> KickedFromServerEvent.DisconnectPlayer.create(unavailable)))));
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
    public void onServerConnected(ServerConnectedEvent event) {
        logins.connected(event.getPlayer().getUniqueId(), event.getServer().getServerInfo().getName());
    }

    /**
     * Lets the account go, unless this was a second connection Velocity turned away while the account is still
     * connected through another one.
     */
    @Subscribe
    public EventTask onDisconnect(DisconnectEvent event) {
        final Player player = event.getPlayer();
        if (proxy.getPlayer(player.getUniqueId()).filter(online -> online != player).isPresent()) {
            return null;
        }
        return EventTask.resumeWhenComplete(logins.logout(player.getUniqueId()));
    }
}
