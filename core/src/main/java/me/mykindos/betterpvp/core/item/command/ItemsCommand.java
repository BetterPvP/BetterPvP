package me.mykindos.betterpvp.core.item.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.menu.viewer.GuiItemViewer;
import me.mykindos.betterpvp.core.item.menu.viewer.RecipeBrowsing;
import org.bukkit.entity.Player;

@Singleton
public class ItemsCommand extends Command {

    private final RecipeBrowsing browsing;

    @Inject
    public ItemsCommand(RecipeBrowsing browsing) {
        this.browsing = browsing;
        this.aliases.add("recipes");
        this.aliases.add("recipe");
    }

    @Override
    public String getName() {
        return "items";
    }

    @Override
    public String getDescription() {
        return "core.command.items.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        new GuiItemViewer(browsing).show(player);
    }
}
