package me.mykindos.betterpvp.core.item.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.item.menu.viewer.GuiItemViewer;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * {@code /refreshitemcache} drops the item viewer cache so the next viewer rebuilds it.
 */
@Singleton
public class RefreshItemCacheCommand extends BrigadierCommand {

    @Inject
    public RefreshItemCacheCommand(ClientManager clientManager) {
        super(clientManager, "refreshitemcache", "core.command.refresh-item-cache.description");
        anySender(this::run);
    }

    private void run(CommandInput input) {
        GuiItemViewer.invalidateCache();
        UtilMessage.message(input.sender(), "core.prefix.command", "core.command.refreshitemcache.success");
    }
}
