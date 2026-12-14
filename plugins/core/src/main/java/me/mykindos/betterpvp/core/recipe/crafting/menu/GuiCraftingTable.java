package me.mykindos.betterpvp.core.recipe.crafting.menu;

import jakarta.inject.Inject;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.inventory.gui.structure.Structure;
import me.mykindos.betterpvp.core.inventory.window.Window;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingManager;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static me.mykindos.betterpvp.core.utilities.Resources.Font.GLYPH;
import me.mykindos.betterpvp.core.resourcepack.Glyphs;

@CustomLog
public class GuiCraftingTable extends AbstractCraftingGui implements Windowed {

    @Inject
    GuiCraftingTable(Core plugin, CraftingManager craftingManager, ItemFactory itemFactory, ClientManager clientManager) {
        super(plugin, craftingManager, itemFactory, clientManager, 9, 5);
        
        applyStructure(new Structure(
                "000000000",
                "0XXX00000",
                "0XXX00R00",
                "0XXX00000",
                "000000000")
                .addIngredient('X', craftingMatrix)
                .addIngredient('R', resultInventory));
    }

    @Override
    public Window show(@NotNull Player player) {
        final Window window = Windowed.super.show(player);
        // refund items in the crafting matrix
        window.addCloseHandler(() -> refund(player));
        return window;
    }

    @Override
    public @NotNull Component getTitle() {
        return Glyphs.shift(-48).append(Glyphs.glyph("menu_crafting_table"));
    }
}
