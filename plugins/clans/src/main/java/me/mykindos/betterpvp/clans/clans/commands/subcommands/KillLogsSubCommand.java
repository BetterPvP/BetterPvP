package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.repository.ClanHistoryStore;
import me.mykindos.betterpvp.clans.logging.menu.ClanKillLogMenu;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

@Singleton
public class KillLogsSubCommand extends ClanSubCommand {

    private final ClanHistoryStore history;

    @Inject
    KillLogsSubCommand(ClanManager clanManager, ClientManager clientManager, ClanHistoryStore history) {
        super(clanManager, clientManager);
        this.history = history;
    }

    @Override
    public String getName() {
        return "killlogs";
    }

    @Override
    public String getDescription() {
        return "clans.command.kill-logs.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

        Clan clan = clanManager.getClanByPlayer(player).orElse(null);
        if (clan == null) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.kill-logs.no-clan");
            return;
        }
        new ClanKillLogMenu(clan, clanManager, history).show(player);
    }

}