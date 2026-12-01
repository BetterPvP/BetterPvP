package me.mykindos.betterpvp.core.recipe.crafting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Crafting: the custom crafting table that replaces the vanilla one, and converting vanilla recipes once every plugin
 * has registered its items.
 */
public final class CraftingFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CraftingFeature(CraftingTableListener craftingTable, CraftingRecipeBootstrap vanillaRecipes) {
        this.listeners = List.of(craftingTable, vanillaRecipes);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
