package me.mykindos.betterpvp.core.item.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.menu.viewer.GuiItemViewer;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import org.bukkit.entity.Player;

/**
 * {@code /items} opens the item and recipe viewer.
 */
@Singleton
public class ItemsCommand extends BrigadierCommand {

    private final ItemFactory itemFactory;
    private final RecipeRegistries recipeRegistries;

    @Inject
    public ItemsCommand(ClientManager clientManager, ItemFactory itemFactory, RecipeRegistries recipeRegistries) {
        super(clientManager, "items", "core.command.items.description");
        this.itemFactory = itemFactory;
        this.recipeRegistries = recipeRegistries;
        getAliases().add("recipes");
        getAliases().add("recipe");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new GuiItemViewer(itemFactory, recipeRegistries).show(player);
    }
}
