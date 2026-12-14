package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.net.Arrival;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * {@code /send <player|all> <label|server>} moves one player, or everyone online, to another server. The target is
 * allocated first, as {@code /server} does, so it is never scaled down under them, and each is sent with a direct
 * arrival, so the target puts them nowhere but on the server.
 */
@Singleton
@CustomLog
public class SendCommand extends Command {

    private final ServerLabel serverLabel;
    private final SiteHosts hosts;
    private final SiteDirectory directory;
    private final PlayerTransfer transfer;
    private final NetworkRoster roster;
    private final NetworkCompletions completions;

    @Inject
    SendCommand(ServerLabel serverLabel, SiteHosts hosts, SiteDirectory directory, PlayerTransfer transfer,
                NetworkRoster roster, NetworkCompletions completions) {
        this.serverLabel = serverLabel;
        this.hosts = hosts;
        this.directory = directory;
        this.transfer = transfer;
        this.roster = roster;
        this.completions = completions;
    }

    @Override
    public String getName() {
        return "send";
    }

    @Override
    public String getDescription() {
        return "core.command.send.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length != 2) {
            UtilMessage.message(player, "core.prefix.command", "core.command.send.usage");
            return;
        }

        final String who = args[0];
        final boolean everyone = who.equalsIgnoreCase("all");
        final String asked = args[1];
        CompletableFuture.supplyAsync(() -> {
            try {
                return serverLabel.resolve(asked);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }).thenCompose(server -> roster.online().thenCompose(online -> {
            final List<PlayerWhereabouts> travellers = new ArrayList<>();
            for (PlayerWhereabouts entry : online) {
                if ((everyone || entry.getName().equalsIgnoreCase(who)) && !server.equals(entry.getServer())) {
                    travellers.add(entry);
                }
            }
            if (!everyone && travellers.isEmpty()) {
                final boolean there = online.stream().anyMatch(entry -> entry.getName().equalsIgnoreCase(who));
                UtilMessage.message(player, "core.prefix.command", there ? "core.command.send.already_there"
                                : "core.command.send.not_online",
                        Component.text(who, NamedTextColor.YELLOW), Component.text(asked, NamedTextColor.YELLOW));
                return CompletableFuture.completedFuture(null);
            }

            return hosts.allocate(server).thenAccept(allocated -> {
                if (!allocated) {
                    UtilMessage.message(player, "core.prefix.command", "core.command.send.unavailable",
                            Component.text(asked, NamedTextColor.YELLOW));
                    return;
                }
                travellers.forEach(traveller -> directory.expect(traveller.getPlayer(), Arrival.direct(server))
                        .thenRun(() -> transfer.transfer(traveller.getPlayer(), server))
                        .exceptionally(error -> {
                            log.warn("Could not send {} to {}", traveller.getName(), server, error).submit();
                            return null;
                        }));
                final Component moved = everyone
                        ? Component.text(travellers.size(), NamedTextColor.GREEN)
                        : Component.text(travellers.getFirst().getName(), NamedTextColor.GREEN);
                UtilMessage.message(player, "core.prefix.command", everyone ? "core.command.send.sending_all"
                        : "core.command.send.sending", moved, Component.text(asked, NamedTextColor.GREEN));
            });
        })).exceptionally(error -> {
            log.warn("Could not send {} to {}", who, asked, error).submit();
            UtilMessage.message(player, "core.prefix.command", "core.command.send.unavailable",
                    Component.text(asked, NamedTextColor.YELLOW));
            return null;
        });
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            final List<String> players = new ArrayList<>(completions.players(args[0]));
            if ("all".startsWith(args[0].toLowerCase(Locale.ROOT))) {
                players.addFirst("all");
            }
            return players;
        }
        return args.length == 2 ? completions.labels(args[1]) : List.of();
    }

    @Override
    public String getArgumentType(int argCount) {
        return ArgumentType.NONE.name();
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.HELPER;
    }
}
