package me.mykindos.betterpvp.clans.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;

/**
 * The iron door, iron trapdoor and water block, and their recipes.
 */
public final class ClansItemsFeature implements Feature {

    private final IronDoor ironDoor;
    private final IronTrapdoor ironTrapdoor;
    private final WaterBlock waterBlock;
    private final CraftingRecipeRegistry recipes;
    private final ItemFactory itemFactory;

    @Inject
    ClansItemsFeature(IronDoor ironDoor, IronTrapdoor ironTrapdoor, WaterBlock waterBlock,
                      CraftingRecipeRegistry recipes, ItemFactory itemFactory) {
        this.ironDoor = ironDoor;
        this.ironTrapdoor = ironTrapdoor;
        this.waterBlock = waterBlock;
        this.recipes = recipes;
        this.itemFactory = itemFactory;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(ironDoor, ironTrapdoor, waterBlock).build();
    }

    // The recipes use vanilla fallback items, so they wait until every item is registered
    @Override
    public void enable() {
        ironDoor.registerRecipes(recipes, itemFactory);
        ironTrapdoor.registerRecipes(recipes, itemFactory);
        waterBlock.registerRecipe(recipes, itemFactory);
    }

}
