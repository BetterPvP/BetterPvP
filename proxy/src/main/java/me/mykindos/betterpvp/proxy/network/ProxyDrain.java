package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.network.ProtocolVersion;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.slf4j.Logger;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Closes this proxy once Placement says it runs an older version.
 * <p>
 * A connection can't move between proxies, so players are sent a transfer packet to the network's public address
 * and come back through a current proxy behind a loading screen. That only works once the load balancer has stopped
 * sending anyone here, or they would land on this proxy again. So the proxy first leaves the Service, waits at least
 * {@code serviceExitSeconds} for that to take effect, warns players in chat while it waits, then moves them. The proxy
 * they land on welcomes them back, see {@link TransferArrivals}. Clients too old for transfers, or a box with no public
 * address, are disconnected with a message to reconnect instead.
 * <p>
 * Arrivals are turned away from the start. The proxy stops once everyone has gone, or after a short grace.
 */
public class ProxyDrain {

    /** How long transferred players get to leave on their own before the proxy stops under them. */
    static final int GRACE_SECONDS = 10;

    private final Object plugin;
    private final ProxyServer proxy;
    private final String name;
    private final int countdownSeconds;
    private final Optional<InetSocketAddress> publicAddress;
    private final ServiceExit serviceExit;
    private final int serviceExitSeconds;
    private final Logger logger;

    private boolean draining;
    private boolean moved;
    private boolean stopped;
    private int remaining;
    private int warnFrom;
    private int grace;
    private ScheduledTask task;

    public ProxyDrain(Object plugin, ProxyServer proxy, String name, int countdownSeconds,
                      Optional<InetSocketAddress> publicAddress, ServiceExit serviceExit, int serviceExitSeconds,
                      Logger logger) {
        this.plugin = plugin;
        this.proxy = proxy;
        this.name = name;
        this.countdownSeconds = countdownSeconds;
        this.publicAddress = publicAddress;
        this.serviceExit = serviceExit;
        this.serviceExitSeconds = serviceExitSeconds;
        this.logger = logger;
    }

    public void listen(ProxyBus bus) {
        bus.subscribe(RolloutMessages.OUTDATED, (topic, payload) -> {
            if (name.equals(payload.get(RolloutMessages.SERVER))) {
                start();
            }
        });
    }

    /** Leaves the Service and starts the countdown. Calling again while it runs does nothing. */
    synchronized void start() {
        if (draining) {
            return;
        }
        draining = true;
        serviceExit.leave();
        // Transfers need the load balancer to have let go of this proxy first, however short the countdown.
        remaining = publicAddress.isPresent() ? Math.max(countdownSeconds, serviceExitSeconds) : countdownSeconds;
        // Players who will be moved hear about it for the whole wait, even on an instant rollout. Players who will be
        // disconnected only get the countdown, as before.
        warnFrom = publicAddress.isPresent() ? remaining : countdownSeconds;
        logger.info("Proxy {} runs an older version, moving its players in {} seconds", name, remaining);
        task = proxy.getScheduler().buildTask(plugin, this::tick).repeat(Duration.ofSeconds(1)).schedule();
    }

    synchronized void tick() {
        if (stopped) {
            return;
        }
        if (moved) {
            if (proxy.getPlayerCount() == 0 || grace-- <= 0) {
                stop();
            }
            return;
        }

        if (remaining <= 0 || proxy.getPlayerCount() == 0) {
            move();
            return;
        }

        if (warnFrom > 0 && remaining <= warnFrom
                && (remaining == warnFrom || remaining == 60 || remaining == 30 || remaining == 10)) {
            final Component left = Component.text(String.format("%d:%02d", remaining / 60, remaining % 60),
                    NamedTextColor.YELLOW);
            proxy.getAllPlayers().forEach(player -> player.sendMessage(Component.translatable(
                    canTransfer(player) ? "proxy.network.closing.countdown-move" : "proxy.network.closing.countdown",
                    NamedTextColor.RED, left)));
        }
        remaining--;
    }

    private void move() {
        moved = true;
        grace = GRACE_SECONDS;
        final Component reconnect = Component.translatable("proxy.network.closing.reconnect");
        int transferred = 0;
        int disconnected = 0;
        for (Player player : List.copyOf(proxy.getAllPlayers())) {
            if (canTransfer(player)) {
                player.transferToHost(publicAddress.get());
                transferred++;
            } else {
                player.disconnect(reconnect);
                disconnected++;
            }
        }
        logger.info("Proxy {} moved {} players to {} and disconnected {}", name, transferred,
                publicAddress.map(InetSocketAddress::toString).orElse("nowhere"), disconnected);
        if (transferred == 0) {
            stop();
        }
    }

    private void stop() {
        stopped = true;
        task.cancel();
        logger.info("Proxy {} is stopping", name);
        proxy.shutdown(Component.translatable("proxy.network.closing.reconnect"));
    }

    private boolean canTransfer(Player player) {
        return publicAddress.isPresent()
                && player.getProtocolVersion().compareTo(ProtocolVersion.MINECRAFT_1_20_5) >= 0;
    }

    @Subscribe(priority = Short.MAX_VALUE)
    public void onPreLogin(PreLoginEvent event) {
        if (isDraining()) {
            event.setResult(PreLoginEvent.PreLoginComponentResult.denied(
                    Component.translatable("proxy.network.closing.reconnect")));
        }
    }

    synchronized boolean isDraining() {
        return draining;
    }
}
