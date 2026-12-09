package me.mykindos.betterpvp.core.recipe.crafting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Crafting: the custom crafting table that replaces the vanilla one, and converting vanilla recipes once every plugin
 * has registered its items.
 */
public final class CraftingFeature extends BaseFeature {

    @Inject
    CraftingFeature(CraftingTableListener craftingTable, CraftingRecipeBootstrap vanillaRecipes) {
        listen(craftingTable, vanillaRecipes);
    }
}
