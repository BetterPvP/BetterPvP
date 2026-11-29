package me.mykindos.betterpvp.champions.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.ability.RegenerationAbility;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapelessCraftingRecipe;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

@Singleton
@ItemKey("champions:mushroom_stew")
@FallbackItem(Material.MUSHROOM_STEW)
@EqualsAndHashCode(callSuper = false)
public class MushroomStew extends BaseItem implements Reloadable {

    private static final ItemStack model;
    private final RegenerationAbility regenerationAbility;

    static {
        model = ItemStack.of(Material.MUSHROOM_STEW);
        model.setData(DataComponentTypes.MAX_STACK_SIZE, 64);
        model.unsetData(DataComponentTypes.CONSUMABLE);
    }

    private transient boolean registered;

    @Inject
    MushroomStew(RegenerationAbility regenerationAbility) {
        super(translatableName("champions.item.mushroom-stew.name"), model, ItemGroup.CONSUMABLE, ItemRarity.UNCOMMON);
        this.regenerationAbility = regenerationAbility;
        regenerationAbility.setConsumesItem(true);
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, regenerationAbility)
                .build());
    }

    @Override
    public void reload() {
        final Config config = Config.item(Champions.class, this);
        double duration = config.getConfig("duration", 5.0, Double.class);
        double cooldown = config.getConfig("cooldown", 8.0, Double.class);
        int level = config.getConfig("level", 2, Integer.class);
        regenerationAbility.setDuration(duration);
        regenerationAbility.setCooldown(cooldown);
        regenerationAbility.setLevel(level);
    }

    @Inject
    private void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory) {
        if (registered) return;
        registered = true;
        final Map<Integer, RecipeIngredient> ingredients = Map.of(
                0, new RecipeIngredient(itemFactory.getFallbackItem(Material.BROWN_MUSHROOM), 1),
                1, new RecipeIngredient(itemFactory.getFallbackItem(Material.RED_MUSHROOM), 1),
                2, new RecipeIngredient(itemFactory.getFallbackItem(Material.BOWL), 1));
        final ShapelessCraftingRecipe recipe = new ShapelessCraftingRecipe(
                this,
                ingredients,
                itemFactory,
                false
        );
        registry.registerRecipe(new NamespacedKey("champions", "mushroom_stew"), recipe);
    }
}
