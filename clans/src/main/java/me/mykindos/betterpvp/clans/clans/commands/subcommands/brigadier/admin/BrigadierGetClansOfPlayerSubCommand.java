package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.logging.menu.ClansOfPlayerMenu;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierGetClansOfPlayerSubCommand extends ClanBrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    @Inject
    protected BrigadierGetClansOfPlayerSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "playerclans", "clans.command.get-clans-of-player.description");
        playerOnly(this::run, target);
    }

    private void run(PlayerInput input) {
        final String targetName = input.get(target);
        final Player player = input.player();
        getOfflineClientByName(targetName, player).thenAccept(clientOptional -> {
            if (clientOptional.isEmpty()) return;
            final Client targetClient = clientOptional.get();
            ClansOfPlayerMenu clansOfPlayerMenu = new ClansOfPlayerMenu(targetClient, clanManager, clientManager, null);
            UtilServer.runTask(JavaPlugin.getPlugin(Clans.class), () -> {
                clansOfPlayerMenu.show(player);
            });
        });
    }
}
