package me.mykindos.betterpvp.core.world.site.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * Admin tooling for sites and their live instances: {@code list}, {@code create}, {@code tp} and {@code delete}.
 */
@Singleton
public class SiteCommand extends BrigadierCommand {

    @Inject
    public SiteCommand(ClientManager clientManager) {
        super(clientManager, "site", "core.command.site.description");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.sites", "core.command.site.usage"));
    }
}
