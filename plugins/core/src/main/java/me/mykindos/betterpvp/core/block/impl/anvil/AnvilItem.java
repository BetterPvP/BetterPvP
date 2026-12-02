package me.mykindos.betterpvp.core.block.impl.anvil;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.DescriptionComponent;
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
@ItemKey("core:anvil")
public class AnvilItem extends BaseItem implements PlacesBlock {

    private static final ItemStack model;
    private transient boolean registered;

    static {
        model = ItemStack.of(Material.PAPER);
        model.editMeta(meta -> {
            meta.setMaxStackSize(1);
            meta.setItemModel(new NamespacedKey("betterpvp", "furniture/blacksmith_v2_anvil"));
        });
    }

    @Inject
    AnvilItem() {
        super(translatableName("core.item.anvil.name"), model, ItemGroup.BLOCK, ItemRarity.COMMON);
        addBaseComponent(DescriptionComponent.translatable(1, "core.item.anvil.lore"));
    }

    @Override
    public @NotNull String getBlockId() {
        return "blacksmith_v2_anvil";
    }

    @Inject
    void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory) {
        if (registered) return;
        registered = true;

        final String[] pattern = new String[] {
                "BBB",
                " I ",
                "III"
        };

        final BaseItem ironIngot = itemFactory.getFallbackItem(Material.IRON_INGOT);
        final BaseItem ironBlock = itemFactory.getFallbackItem(Material.IRON_BLOCK);
        final ShapedCraftingRecipe.Builder builder = new ShapedCraftingRecipe.Builder(this, pattern, itemFactory);
        builder.setIngredient('I', new RecipeIngredient(ironIngot, 1));
        builder.setIngredient('B', new RecipeIngredient(ironBlock, 1));
        registry.registerRecipe(new NamespacedKey("core", "anvil"), builder.build());
    }
} 