package me.mykindos.betterpvp.hub.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.hub.Hub;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * {@code /hub reload} reloads the Hub's config, reloadables and commands.
 */
@Singleton
public class HubCommand extends BrigadierCommand {

    private final Hub hub;
    private final HubCommandLoader commandLoader;
    private final BrigadierHubCommandLoader brigadierCommandLoader;

    @Inject
    public HubCommand(ClientManager clientManager, Hub hub, HubCommandLoader commandLoader, BrigadierHubCommandLoader brigadierCommandLoader) {
        super(clientManager, "hub", "hub.command.hub.description");
        this.hub = hub;
        this.commandLoader = commandLoader;
        this.brigadierCommandLoader = brigadierCommandLoader;
        anySender(this::reload, literal("reload"));
    }

    private void reload(CommandInput input) {
        hub.reload();
        hub.getReloadables().forEach(Reloadable::reload);

        brigadierCommandLoader.reload();
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        commandLoader.reload(hub.getClass().getPackageName());

        UtilMessage.message(input.sender(), "core.prefix.hub", "hub.command.reload.success");
    }
}
