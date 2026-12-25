package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;

import java.util.Locale;
import java.util.UUID;

/**
 * Guards the build server, and answers {@code /server build}, {@code /send <player> build} and {@code /leave}.
 * <p>
 * The game servers have a {@code /server} and {@code /send} of their own. Anything that is not about the build server,
 * or comes from someone who may not use it, goes on to them untouched.
 */
public class BuildListener {

    private final ProxyServer proxy;
    private final BuildAccess access;
    private final BuildTrips trips;

    public BuildListener(ProxyServer proxy, BuildAccess access, BuildTrips trips) {
        this.proxy = proxy;
        this.access = access;
        this.trips = trips;
    }

    @Subscribe
    public void onCommand(CommandExecuteEvent event) {
        if (event.getResult().isAllowed() && answer(event.getCommandSource(), event.getCommand().trim().split("\\s+"))) {
            event.setResult(CommandExecuteEvent.CommandResult.denied());
        }
    }

    private boolean answer(CommandSource source, String[] words) {
        switch (words[0].toLowerCase(Locale.ROOT)) {
            case "server" -> {
                if (words.length < 2 || !words[1].equalsIgnoreCase("build")
                        || !(source instanceof Player player) || !player.hasPermission(BuildAccess.JOIN)) {
                    return false;
                }
                if (words.length > 2) {
                    player.sendMessage(Component.translatable("proxy.build.usage"));
                } else {
                    trips.go(player);
                }
                return true;
            }
            case "send" -> {
                if (words.length != 3 || !words[2].equalsIgnoreCase("build")
                        || !source.hasPermission(BuildAccess.SEND)) {
                    return false;
                }
                if (words[1].equalsIgnoreCase("all")) {
                    source.sendMessage(Component.translatable("proxy.build.send.usage"));
                } else {
                    trips.send(source, words[1]);
                }
                return true;
            }
            case "leave" -> {
                if (words.length != 1 || !(source instanceof Player player) || !trips.isBuilding(player)) {
                    return false;
                }
                trips.leave(player);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Last, so it judges the server the player really ends up on. */
    @Subscribe(priority = Short.MIN_VALUE)
    public void onPreConnect(ServerPreConnectEvent event) {
        final Player player = event.getPlayer();
        final boolean building = event.getResult().getServer().map(BuildAccess::isBuildServer).orElse(false);
        if (building && !access.enter(player)) {
            event.setResult(ServerPreConnectEvent.ServerResult.denied());
            player.sendMessage(Component.translatable("proxy.build.denied"));
        }
    }

    /** Ignores a second connection that was turned away while the account is still online through another one. */
    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        final UUID uuid = event.getPlayer().getUniqueId();
        if (proxy.getPlayer(uuid).filter(online -> online != event.getPlayer()).isEmpty()) {
            trips.cancel(uuid);
            access.forget(uuid);
        }
    }
}
