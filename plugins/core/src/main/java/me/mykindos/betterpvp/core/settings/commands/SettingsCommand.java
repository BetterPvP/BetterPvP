package me.mykindos.betterpvp.core.settings.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.settings.menus.SettingsMenu;
import org.bukkit.entity.Player;

@Singleton
public class SettingsCommand extends Command {

    private final ClientManager clientManager;

    @Inject
    SettingsCommand(ClientManager clientManager) {
        this.clientManager = clientManager;
        this.aliases.add("prefs");
    }

    @Override
    public String getName() {
        return "settings";
    }

    @Override
    public String getDescription() {
        return "core.command.settings.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        new SettingsMenu(player, client).show(player);
    }


}
