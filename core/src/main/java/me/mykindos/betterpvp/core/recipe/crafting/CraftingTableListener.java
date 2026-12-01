package me.mykindos.betterpvp.core.recipe.crafting;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.recipe.crafting.menu.CraftingTableMenus;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.CraftingInventory;

@Singleton
@BPvPListener
public class CraftingTableListener implements Listener {

    private final CraftingTableMenus craftingTables;

    @Inject
    CraftingTableListener(CraftingTableMenus craftingTables) {
        this.craftingTables = craftingTables;
    }

    /**
     * Intercepts vanilla crafting table opens and replaces with custom GUI
     */
    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getView().getTopInventory() instanceof CraftingInventory)) {
            return;
        }

        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        event.setCancelled(true);
        craftingTables.create().show(player);
    }

}

