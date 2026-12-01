package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.repository.ClanHistoryStore;
import me.mykindos.betterpvp.clans.logging.menu.ClansOfPlayerMenu;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@CustomLog
@Singleton
public class GetClansOfPlayerSubCommand extends ClanSubCommand {

    // Passed in, since it schedules back onto the main thread from the thread a player search finishes on
    private final Clans clans;
    private final ClanHistoryStore history;

    @Inject
    GetClansOfPlayerSubCommand(ClanManager clanManager, ClientManager clientManager, Clans clans,
                               ClanHistoryStore history) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.history = history;
    }

    @Override
    public String getName() {
        return "playerclans";
    }

    @Override
    public String getDescription() {
        return "clans.command.get-clans-of-player.description";
    }

    @Override
    public String getUsage() {
        return super.getUsage() + " <player>";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

        if (args.length < 1) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.player-clans.usage", Component.text(getUsage()));
            return;
        }

        clientManager.search().offline(args[0]).thenAcceptAsync(clientOptional -> {
            if (clientOptional.isEmpty()) {
                UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.player-clans.not-found", Component.text(args[0], NamedTextColor.GREEN));
                return;
            }
            Client targetClient = clientOptional.get();
            ClansOfPlayerMenu clansOfPlayerMenu = new ClansOfPlayerMenu(targetClient, clanManager, clientManager,
                    history, null);
            UtilServer.runTask(clans, () -> {
                clansOfPlayerMenu.show(player);
            });
        });

    }

    @Override
    public String getArgumentType(int argCount) {
        if (argCount == 1) {
            return ArgumentType.PLAYER.name();
        }
        return ArgumentType.NONE.name();
    }

    @Override
    public boolean canExecuteWithoutClan() {
        return true;
    }
}
