package me.mykindos.betterpvp.proxy.buildserver;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.RootCommandNode;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.command.PlayerAvailableCommandsEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Locale;
import java.util.UUID;

/**
 * Guards the build server, and answers {@code /server build}, {@code /send <player> build} and {@code /leave}.
 * <p>
 * The game servers have a {@code /server} and {@code /send} of their own. Anything that is not about the build server,
 * or comes from someone who may not use it, goes on to them untouched. The build server has no {@code /server}, so there
 * every form of it points to {@code /leave}.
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
                if (!(source instanceof Player player)) {
                    return false;
                }
                if (trips.isBuilding(player)) {
                    player.sendMessage(Component.translatable("proxy.build.already-here", NamedTextColor.YELLOW));
                    return true;
                }
                if (words.length < 2 || !words[1].equalsIgnoreCase("build") || !player.hasPermission(BuildAccess.JOIN)) {
                    return false;
                }
                if (words.length > 2) {
                    player.sendMessage(Component.translatable("proxy.build.usage", NamedTextColor.RED));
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
                    source.sendMessage(Component.translatable("proxy.build.send.usage", NamedTextColor.RED));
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

    /** The servers don't know these commands, so their autocomplete is added to the list the server sends. */
    @Subscribe
    public void onAvailableCommands(PlayerAvailableCommandsEvent event) {
        addCommands(event.getRootNode(), event.getPlayer());
    }

    private <S> void addCommands(RootCommandNode<S> root, Player player) {
        if (trips.isBuilding(player)) {
            root.addChild(LiteralArgumentBuilder.<S>literal("leave").executes(context -> Command.SINGLE_SUCCESS).build());
        } else if (player.hasPermission(BuildAccess.JOIN)) {
            // Joins the server's own /server when it sent one
            root.addChild(LiteralArgumentBuilder.<S>literal("server")
                    .then(LiteralArgumentBuilder.<S>literal("build").executes(context -> Command.SINGLE_SUCCESS)).build());
        }
    }

    /** Last, so it judges the server the player really ends up on. */
    @Subscribe(priority = Short.MIN_VALUE)
    public void onPreConnect(ServerPreConnectEvent event) {
        final Player player = event.getPlayer();
        final boolean building = event.getResult().getServer().map(BuildAccess::isBuildServer).orElse(false);
        if (building && !access.enter(player)) {
            event.setResult(ServerPreConnectEvent.ServerResult.denied());
            player.sendMessage(Component.translatable("proxy.build.denied", NamedTextColor.RED));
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
