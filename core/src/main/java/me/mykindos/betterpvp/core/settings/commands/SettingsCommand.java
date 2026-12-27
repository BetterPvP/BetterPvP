package me.mykindos.betterpvp.core.settings.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.settings.menus.SettingsMenu;
import org.bukkit.entity.Player;

/**
 * Opens the executor's settings menu.
 */
@Singleton
public class SettingsCommand extends BrigadierCommand {

    @Inject
    public SettingsCommand(ClientManager clientManager) {
        super(clientManager, "settings", "core.command.settings.description");
        getAliases().add("prefs");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new SettingsMenu(player, input.client()).show(player);
    }
}
