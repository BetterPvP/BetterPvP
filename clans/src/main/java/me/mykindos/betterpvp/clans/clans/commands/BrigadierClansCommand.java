package me.mykindos.betterpvp.clans.clans.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import java.util.Optional;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.menus.ClanMenu;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
public class BrigadierClansCommand extends ClanBrigadierCommand {

    // Suggestions here would also show every subcommand, whether or not the player can run it
    private final CommandArgument<String> clanOrMember = CommandArgument.of("Clan Name | Clan Member", StringArgumentType::string);

    @Inject
    protected BrigadierClansCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "clan", "clans.command.clan.description");
        this.getAliases().addAll(List.of("c", "f", "faction"));
        clanOnly(this::openOwnClan);
        playerOnly(this::openClan, clanOrMember);
    }

    private void openOwnClan(ClanInput input) {
        final Player executor = input.player();
        final Clan executorClan = input.clan();
        openClanMenu(executor, executorClan, executorClan);
    }

    private void openClan(PlayerInput input) {
        final String targetName = input.get(clanOrMember);
        final Player executor = input.player();
        final Clan playerClan = clanManager.getClanByPlayer(executor).orElse(null);
        final CommandSender sender = input.sender();

        final Optional<Clan> clanNameOptional = clanManager.getClanByName(targetName);
        //do by clanname first
        if (clanNameOptional.isPresent()) {
            final Clan targetClan = clanNameOptional.get();
            openClanMenu(executor, playerClan, targetClan);
            return;
        }

        //then by player name
        getOfflineClientByName(targetName, sender).thenAccept(clientOptional -> {
            if (clientOptional.isEmpty()) return;
            final Client targetClient = clientOptional.get();
            final Optional<Clan> targetClanOptional = getClanByClient(targetClient, sender);
            if (targetClanOptional.isEmpty()) return;
            final Clan targetClan = targetClanOptional.get();
            openClanMenu(executor, playerClan, targetClan);
        });
    }

    private void openClanMenu(Player player, Clan playerClan, Clan clan) {
        // We swap back to main thread, because the menu is not thread-safe and can lead to players having a bugged inventory (dupe items)
        UtilServer.runTask(JavaPlugin.getPlugin(Clans.class), () -> new ClanMenu(player, playerClan, clan).show(player));
    }
}
