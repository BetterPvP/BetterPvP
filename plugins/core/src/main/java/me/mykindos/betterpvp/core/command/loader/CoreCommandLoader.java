package me.mykindos.betterpvp.core.command.loader;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;

/**
 * Core's command loader: core's features register their commands through it, and {@code /core reload} re-reads
 * their settings.
 */
@Singleton
public class CoreCommandLoader extends CommandLoader {

    @Inject
    CoreCommandLoader(Core plugin, CommandManager commandManager, ClientManager clientManager) {
        super(plugin, commandManager, clientManager);
    }
}
