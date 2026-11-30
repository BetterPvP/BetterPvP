package me.mykindos.betterpvp.clans.clans.transport.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.transport.ClanTravelHubMenu;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import org.bukkit.entity.Player;

@Singleton
public class TransportCommand extends Command {

    private final ClanManager clanManager;

    @Inject
    TransportCommand(ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @Override
    public String getName() {
        return "transport";
    }

    @Override
    public String getDescription() {
        return "clans.command.transport.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        new ClanTravelHubMenu(player, client, clanManager).show(player);
    }
}
