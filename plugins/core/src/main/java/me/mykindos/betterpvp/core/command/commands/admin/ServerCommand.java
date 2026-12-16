package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.net.Arrival;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * {@code /server <label|server>} sends staff to another server. The target is allocated first, so it is never
 * scaled down while they are on it, and a direct arrival is written for them, so the target puts them nowhere but on
 * the server.
 */
@Singleton
@CustomLog
public class ServerCommand extends Command {

    private final Core core;
    private final ServerLabel serverLabel;
    private final SiteHosts hosts;
    private final SiteDirectory directory;
    private final PlayerTransfer transfer;
    private final NetworkCompletions completions;

    @Inject
    ServerCommand(Core core, ServerLabel serverLabel, SiteHosts hosts, SiteDirectory directory, PlayerTransfer transfer,
                  NetworkCompletions completions) {
        this.core = core;
        this.serverLabel = serverLabel;
        this.hosts = hosts;
        this.directory = directory;
        this.transfer = transfer;
        this.completions = completions;
    }

    @Override
    public String getName() {
        return "server";
    }

    @Override
    public String getDescription() {
        return "core.command.server.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length != 1) {
            UtilMessage.message(player, "core.prefix.command", "core.command.server.usage");
            return;
        }

        final String asked = args[0];
        CompletableFuture.supplyAsync(() -> {
            try {
                return serverLabel.resolve(asked);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }).thenCompose(server -> {
            if (server.equals(Core.getCurrentRealm().getServer().getName())) {
                UtilMessage.message(player, "core.prefix.command", "core.command.server.already_here",
                        Component.text(serverLabel.get(), NamedTextColor.GREEN));
                return CompletableFuture.completedFuture(null);
            }
            return hosts.allocate(server).thenCompose(allocated -> {
                if (!allocated) {
                    UtilMessage.message(player, "core.prefix.command", "core.command.server.unavailable",
                            Component.text(asked, NamedTextColor.YELLOW));
                    return CompletableFuture.completedFuture(null);
                }
                return directory.expect(player.getUniqueId(), Arrival.direct(server)).thenRun(() -> {
                    UtilMessage.message(player, "core.prefix.command", "core.command.server.sending",
                            Component.text(asked, NamedTextColor.GREEN));
                    UtilServer.runTask(core, () -> transfer.transfer(player, server));
                });
            });
        }).exceptionally(error -> {
            log.warn("Could not send {} to {}", player.getName(), asked, error).submit();
            UtilMessage.message(player, "core.prefix.command", "core.command.server.unavailable",
                    Component.text(asked, NamedTextColor.YELLOW));
            return null;
        });
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? completions.labels(args[0]) : List.of();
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
