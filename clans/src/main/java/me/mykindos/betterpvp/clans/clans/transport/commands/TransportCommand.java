package me.mykindos.betterpvp.clans.clans.transport.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.transport.ClanTravelHubMenu;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

/**
 * Opens the travel hub menu.
 */
@Singleton
public class TransportCommand extends BrigadierCommand {

    private final ClanManager clanManager;

    @Inject
    public TransportCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, "transport", "clans.command.transport.description");
        this.clanManager = clanManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new ClanTravelHubMenu(player, input.client(), clanManager).show(player);
    }
}
