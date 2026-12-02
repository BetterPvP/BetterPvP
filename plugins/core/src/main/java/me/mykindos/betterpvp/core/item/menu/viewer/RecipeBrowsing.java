package me.mykindos.betterpvp.core.item.menu.viewer;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.pagination.LoreRotationClock;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;

/**
 * What the item viewer, the recipe viewers and their buttons need. Whoever opens the item viewer passes it in, and
 * each menu hands it on to the menus and buttons it builds.
 */
@Getter
@Singleton
public final class RecipeBrowsing {

    private final Core plugin;
    private final ItemFactory itemFactory;
    private final RecipeRegistries recipeRegistries;
    private final LoreRotationClock rotationClock;

    @Inject
    RecipeBrowsing(Core plugin, ItemFactory itemFactory, RecipeRegistries recipeRegistries,
                   LoreRotationClock rotationClock) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
        this.recipeRegistries = recipeRegistries;
        this.rotationClock = rotationClock;
    }
}
