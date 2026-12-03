package me.mykindos.betterpvp.core.block.impl.smelter;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.DescriptionComponent;
import me.mykindos.betterpvp.core.item.impl.CharcoalItem;
import me.mykindos.betterpvp.core.item.impl.CutStone;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import me.mykindos.betterpvp.core.block.custom.PlacesBlock;

@Singleton
@ItemKey("core:smelter")
public class SmelterItem extends BaseItem implements PlacesBlock {

    private static final ItemStack model;
    private transient boolean registered;

    static {
        model = ItemStack.of(Material.PAPER);
        model.editMeta(meta -> {
            meta.setMaxStackSize(1);
            meta.setItemModel(new NamespacedKey("betterpvp", "furniture/blacksmith_v2_furnace"));
        });
    }

    @Inject
    SmelterItem() {
        super(translatableName("core.item.smelter.name"), model, ItemGroup.BLOCK, ItemRarity.COMMON);
        addBaseComponent(DescriptionComponent.translatable(1, "core.item.smelter.lore"));
    }

    @Override
    public @NotNull String getBlockId() {
        return "blacksmith_v2_furnace";
    }

    @Inject
    void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory, CharcoalItem charcoalItem, CutStone cutStone) {
        if (registered) return;
        registered = true;
        String[] pattern = new String[] {
                "CCC",
                "CFC",
                "COC"
        };
        final BaseItem blastFurnace = itemFactory.getFallbackItem(Material.BLAST_FURNACE);
        final ShapedCraftingRecipe.Builder builder = new ShapedCraftingRecipe.Builder(this, pattern, itemFactory);
        builder.setIngredient('C', new RecipeIngredient(cutStone, 1));
        builder.setIngredient('F', new RecipeIngredient(blastFurnace, 1));
        builder.setIngredient('O', new RecipeIngredient(charcoalItem, 1));
        registry.registerRecipe(new NamespacedKey("core", "smelter"), builder.build());
    }
}
