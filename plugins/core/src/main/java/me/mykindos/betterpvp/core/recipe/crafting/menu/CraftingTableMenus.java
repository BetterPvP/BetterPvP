package me.mykindos.betterpvp.core.recipe.crafting.menu;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Hands out crafting table menus. Each open gets a menu of its own, since it holds that player's crafting grid.
 */
@Singleton
public class CraftingTableMenus {

    private final Provider<GuiCraftingTable> tables;

    @Inject
    CraftingTableMenus(Provider<GuiCraftingTable> tables) {
        this.tables = tables;
    }

    public GuiCraftingTable create() {
        return tables.get();
    }
}
