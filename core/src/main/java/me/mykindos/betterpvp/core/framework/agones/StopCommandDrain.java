package me.mykindos.betterpvp.core.framework.agones;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Runs {@code /stop} and {@code /restart} as a {@link ServerDrain#drain() drain} on a server that can move players to
 * another, so everyone is moved on instead of disconnected by Paper's shutdown kick. The drain stops the server once it
 * is empty. Only a sender allowed the command itself starts it.
 */
@BPvPListener
@Singleton
@CustomLog
public class StopCommandDrain implements Listener {

    private final ServerDrain drain;
    private final NetworkLayer network;

    @Inject
    public StopCommandDrain(@NotNull ServerDrain drain, @NotNull NetworkLayer network) {
        this.drain = drain;
        this.network = network;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (stops(event.getPlayer(), event.getMessage().substring(1))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onServerCommand(ServerCommandEvent event) {
        if (stops(event.getSender(), event.getCommand())) {
            event.setCancelled(true);
        }
    }

    /** Drains instead of running the command, when it is a stop this sender may run. */
    boolean stops(@NotNull CommandSender sender, @NotNull String line) {
        final String label = line.trim().split(" ", 2)[0].toLowerCase(Locale.ROOT);
        final String name = label.substring(label.indexOf(':') + 1);
        if (!(name.equals("stop") || name.equals("restart")) || !network.transfer().isAvailable()) {
            return false;
        }

        final Command command = Bukkit.getCommandMap().getCommand(label);
        if (command == null || !command.testPermissionSilent(sender)) {
            return false;
        }

        log.info("{} ran /{}, moving players off before stopping", sender.getName(), name).submit();
        drain.drain();
        return true;
    }
}
