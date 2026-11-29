package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.slf4j.Logger;

import java.time.Duration;
import java.util.List;

/**
 * Closes this proxy once Placement says it runs an older version. Players are warned for the countdown, then
 * disconnected with a message to reconnect, which brings them back through a current proxy, and the proxy stops.
 * Arrivals are turned away from the start. A countdown of zero disconnects everyone at once.
 */
public class ProxyDrain {

    private final Object plugin;
    private final ProxyServer proxy;
    private final String name;
    private final int countdownSeconds;
    private final Logger logger;

    private boolean draining;
    private int remaining;
    private ScheduledTask task;

    public ProxyDrain(Object plugin, ProxyServer proxy, String name, int countdownSeconds, Logger logger) {
        this.plugin = plugin;
        this.proxy = proxy;
        this.name = name;
        this.countdownSeconds = countdownSeconds;
        this.logger = logger;
    }

    public void listen(ProxyBus bus) {
        bus.subscribe(RolloutMessages.OUTDATED, (topic, payload) -> {
            if (name.equals(payload.get(RolloutMessages.SERVER))) {
                start();
            }
        });
    }

    /** Starts the countdown. Calling again while it runs does nothing. */
    synchronized void start() {
        if (draining) {
            return;
        }
        draining = true;
        remaining = countdownSeconds;
        logger.info("Proxy {} runs an older version, closing it in {} seconds", name, countdownSeconds);
        task = proxy.getScheduler().buildTask(plugin, this::tick).repeat(Duration.ofSeconds(1)).schedule();
    }

    synchronized void tick() {
        if (remaining <= 0 || proxy.getPlayerCount() == 0) {
            close();
            return;
        }

        if (remaining == countdownSeconds || remaining == 60 || remaining == 30 || remaining == 10) {
            final Component left = Component.text(String.format("%d:%02d", remaining / 60, remaining % 60),
                    NamedTextColor.YELLOW);
            final Component warning = Component.translatable("proxy.network.closing.countdown", NamedTextColor.RED, left);
            proxy.getAllPlayers().forEach(player -> player.sendMessage(warning));
        }
        remaining--;
    }

    private void close() {
        task.cancel();
        final Component reconnect = Component.translatable("proxy.network.closing.reconnect");
        for (Player player : List.copyOf(proxy.getAllPlayers())) {
            player.disconnect(reconnect);
        }
        logger.info("Proxy {} disconnected its players and is stopping", name);
        proxy.shutdown(reconnect);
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
