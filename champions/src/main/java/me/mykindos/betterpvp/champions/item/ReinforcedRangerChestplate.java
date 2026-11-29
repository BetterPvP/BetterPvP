package me.mykindos.betterpvp.champions.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemArmorTrim;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.component.armor.RoleArmorComponent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.model.ArmorItem;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

@Singleton
@ItemKey("champions:reinforced_ranger_chestplate")
public class ReinforcedRangerChestplate extends ArmorItem {

    private transient boolean registered;

    @Inject
    ReinforcedRangerChestplate(Champions champions) {
        super(champions, translatableName("champions.item.reinforced-ranger-chestplate.name"), Item.builder(Material.CHAINMAIL_CHESTPLATE)
                .data(DataComponentTypes.TRIM, ItemArmorTrim.itemArmorTrim(new ArmorTrim(TrimMaterial.NETHERITE, TrimPattern.HOST)).build())
                .build(), ItemRarity.UNCOMMON);
        addBaseComponent(new RoleArmorComponent(Role.RANGER));
    }

    @Inject
    private void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory) {
        if (registered) return;
        registered = true;
        final BaseItem ingot = itemFactory.getFallbackItem(Material.EMERALD);
        final BaseItem block = itemFactory.getFallbackItem(Material.EMERALD_BLOCK);

        final ShapedCraftingRecipe.Builder builder = new ShapedCraftingRecipe.Builder(this, new String[] {
                "I I",
                "IBI",
                "III",
        }, itemFactory);
        builder.setIngredient('I', new RecipeIngredient(ingot, 1));
        builder.setIngredient('B', new RecipeIngredient(block, 1));
        registry.registerRecipe(new NamespacedKey("champions", "reinforced_ranger_chestplate"), builder.build());
    }
}
