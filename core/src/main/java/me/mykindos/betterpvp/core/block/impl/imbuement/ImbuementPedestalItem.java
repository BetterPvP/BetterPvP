package me.mykindos.betterpvp.core.block.impl.imbuement;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.DescriptionComponent;
import me.mykindos.betterpvp.core.item.impl.CutStone;
import me.mykindos.betterpvp.core.item.impl.EternalFlame;
import me.mykindos.betterpvp.core.item.impl.RunicPlate;
import me.mykindos.betterpvp.core.item.impl.ShadowQuill;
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
@ItemKey("core:imbuement_pedestal")
public class ImbuementPedestalItem extends BaseItem implements PlacesBlock {

    private static final ItemStack model;
    private transient boolean registered;

    static {
        model = ItemStack.of(Material.PAPER);
        model.editMeta(meta -> {
            meta.setMaxStackSize(1);
            meta.setItemModel(new NamespacedKey("betterpvp", "furniture/brazier_stone_short_purple"));
        });
    }

    @Inject
    ImbuementPedestalItem() {
        super(translatableName("core.item.imbuement-pedestal.name"), model, ItemGroup.BLOCK, ItemRarity.RARE);
        addBaseComponent(DescriptionComponent.translatable(1, "core.item.imbuement-pedestal.lore"));
    }

    @Override
    public @NotNull String getBlockId() {
        return "imbuement_pedestal";
    }

    @Inject
    void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory, ShadowQuill shadowQuill,
                                CutStone cutStone, RunicPlate runicPlate, EternalFlame eternalFlame) {
        if (registered) return;
        registered = true;
        String[] pattern = new String[] {
                " E ",
                "RSR",
                "CCC"
        };

        final ShapedCraftingRecipe.Builder builder = new ShapedCraftingRecipe.Builder(this, pattern, itemFactory);
        builder.setIngredient('E', new RecipeIngredient(eternalFlame, 1));
        builder.setIngredient('R', new RecipeIngredient(runicPlate, 1));
        builder.setIngredient('S', new RecipeIngredient(shadowQuill, 1));
        builder.setIngredient('C', new RecipeIngredient(cutStone, 1));
        registry.registerRecipe(new NamespacedKey("core", "imbuement_pedestal"), builder.build());
    }

} 