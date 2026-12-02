package me.mykindos.betterpvp.core.metal;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.impl.Blackroot;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.ShapelessCraftingRecipe;
import me.mykindos.betterpvp.core.recipe.smelting.AlloyRegistry;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipeBuilder;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipeRegistry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import java.util.Map;

@Singleton
public class MetalRecipeBootstrap {

    private final ItemFactory itemFactory;
    private final SmeltingRecipeRegistry recipeRegistry;
    private final AlloyRegistry alloyRegistry;
    private final Steel.Alloy steel;
    private final Runesteel.Alloy runesteel;
    private final Runesteel.Fragment runebloodOre;
    private final FissureQuartz.Item fissureQuartz;
    private final Blackroot blackroot;
    private final CraftingRecipeRegistry craftingRegistry;
    private final Runesteel.Ingot runesteelIngot;
    private final Runesteel.Billet runesteelBillet;
    private final Runesteel.BlockItem runesteelBlock;

    @Inject
    MetalRecipeBootstrap(ItemFactory itemFactory, SmeltingRecipeRegistry recipeRegistry, AlloyRegistry alloyRegistry,
                         Steel.Alloy steel, Runesteel.Alloy runesteel, Runesteel.Fragment runebloodOre,
                         FissureQuartz.Item fissureQuartz, Blackroot blackroot, CraftingRecipeRegistry craftingRegistry,
                         Runesteel.Ingot runesteelIngot, Runesteel.Billet runesteelBillet,
                         Runesteel.BlockItem runesteelBlock) {
        this.itemFactory = itemFactory;
        this.recipeRegistry = recipeRegistry;
        this.alloyRegistry = alloyRegistry;
        this.steel = steel;
        this.runesteel = runesteel;
        this.runebloodOre = runebloodOre;
        this.fissureQuartz = fissureQuartz;
        this.blackroot = blackroot;
        this.craftingRegistry = craftingRegistry;
        this.runesteelIngot = runesteelIngot;
        this.runesteelBillet = runesteelBillet;
        this.runesteelBlock = runesteelBlock;
    }

    public void register() {
        // Steel
        final SmeltingRecipeBuilder steelBuilder = new SmeltingRecipeBuilder();
        steelBuilder.setPrimaryResult(steel, 1000);
        steelBuilder.addIngredient(itemFactory.getFallbackItem(Material.IRON_INGOT), 10);
        steelBuilder.addIngredient(itemFactory.getFallbackItem(Material.COAL_BLOCK), 2);
        recipeRegistry.registerRecipe(new NamespacedKey("core", "steel"), steelBuilder.build(itemFactory));
        alloyRegistry.registerAlloy(steel);

        // Runesteel
        final SmeltingRecipeBuilder runesteelBuilder = new SmeltingRecipeBuilder();
        runesteelBuilder.setPrimaryResult(runesteel, 500);
        runesteelBuilder.addIngredient(blackroot, 4);
        runesteelBuilder.addIngredient(runebloodOre, 1);
        runesteelBuilder.addIngredient(fissureQuartz, 2);
        recipeRegistry.registerRecipe(new NamespacedKey("core", "runesteel"), runesteelBuilder.build(itemFactory));
        alloyRegistry.registerAlloy(runesteel);

        // Runesteel billets and blocks
        craftingRegistry.registerRecipe(new NamespacedKey("core", "runesteel_billet"),
                new ShapelessCraftingRecipe(runesteelBillet, Map.of(0, new RecipeIngredient(runesteelIngot, 1),
                        1, new RecipeIngredient(runesteelIngot, 1)), itemFactory, false));
        final ShapedCraftingRecipe.Builder blockBuilder = new ShapedCraftingRecipe.Builder(runesteelBlock,
                new String[]{"AAA", "AAA", "AAA"}, itemFactory);
        blockBuilder.setIngredient('A', new RecipeIngredient(runesteelBillet, 1));
        craftingRegistry.registerRecipe(new NamespacedKey("core", "runesteel_block"), blockBuilder.build());
    }
}
