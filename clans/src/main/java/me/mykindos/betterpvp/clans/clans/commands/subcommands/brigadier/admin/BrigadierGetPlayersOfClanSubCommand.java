package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.logging.menu.PlayersOfClanMenu;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierGetPlayersOfClanSubCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan);

    @Inject
    protected BrigadierGetPlayersOfClanSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "clanplayers", "clans.command.get-players-of-clan.description");
        playerOnly(this::run, clan);
    }

    private void run(PlayerInput input) {
        final Clan target = input.get(clan);
        final Player player = input.player();
        new PlayersOfClanMenu(target.getName(), target.getId(), clanManager, clientManager, null).show(player);
    }
}
