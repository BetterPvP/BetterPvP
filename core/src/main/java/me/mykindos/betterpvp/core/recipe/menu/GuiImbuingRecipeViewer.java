package me.mykindos.betterpvp.core.recipe.menu;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipe;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.PaginatedLoreItem;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.menu.viewer.ItemButton;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.InfoTabButton;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.List;

import static me.mykindos.betterpvp.core.utilities.Resources.Font.GLYPH;
import me.mykindos.betterpvp.core.resourcepack.Glyphs;

public class GuiImbuingRecipeViewer extends AbstractGui implements Windowed {

    private static final URL url;

    static {
        try {
            url = URI.create("https://wiki.betterpvp.net/").toURL();
        } catch (MalformedURLException e) {
            throw new RuntimeException(e);
        }
    }

    public GuiImbuingRecipeViewer(ImbuementRecipe recipe) {
        super(7, 5);
        final CoreServices services = JavaPlugin.getPlugin(Core.class).getServices();
        ItemFactory itemFactory = services.itemFactory();

        for (int x = 4; x <= 6; x++) {
            for (int y = 1; y <= 3; y++) {
                int index = (y - 1) * 3 + x - 4;
                final RecipeIngredient ingredient = recipe.getIngredients().get(index);
                if (ingredient == null) {
                    continue;
                }

                final BaseItem baseItem = ingredient.getBaseItem();
                final int amount = ingredient.getAmount();
                final ItemInstance instance = itemFactory.createPreview(baseItem);
                instance.getItemStack().setAmount(amount);
                setItem(x, y, new ItemButton(instance));
            }
        }

        // Result
        setItem(15, new PaginatedLoreItem(recipe.previewResult().getPrimaryResult(), null));
        setItem(5, InfoTabButton.builder()
                // todo: wiki entry
                .icon(itemFactory.createPreview(itemFactory.getItemRegistry().getItem("core:imbuement_pedestal")).createItemStack())
                .wikiEntry("Test", url)
                .descriptionLines(List.of(Translations.rawComponentLines("core.menu.recipe.imbuing.info.description")))
                .build());
        setBackground(Menu.INVISIBLE_BACKGROUND_ITEM);
    }

    @Override
    public @NotNull Component getTitle() {
        return Glyphs.shift(-48).append(Glyphs.glyph("menu_recipe_viewer_imbuing"));
    }
}
