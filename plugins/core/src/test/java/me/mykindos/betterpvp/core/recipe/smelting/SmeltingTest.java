package me.mykindos.betterpvp.core.recipe.smelting;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static me.mykindos.betterpvp.core.recipe.RecipeBench.slots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@DisplayName("Smelting melts ores into a measured amount of liquid alloy")
class SmeltingTest {

    private final RecipeBench bench = new RecipeBench();
    private final BaseItem iron = mock(BaseItem.class);
    private final BaseItem coal = mock(BaseItem.class);
    private final BaseItem stone = mock(BaseItem.class);
    private final Alloy steel = alloy("Steel", 1200f);
    private final Alloy bronze = alloy("Bronze", 900f);
    private final RecipeRegistries registries = mock(RecipeRegistries.class);
    private final SmeltingRecipeRegistry registry = new SmeltingRecipeRegistry(registries);
    private final SmeltingService service = new SmeltingService(registry, bench.factory());
    private final SmeltingRecipe steelRecipe = SmeltingRecipeBuilder.create()
            .addIngredient(iron, 2)
            .addIngredient(coal, 1)
            .setPrimaryResult(steel, 250)
            .build(bench.factory());

    @Test
    @DisplayName("a recipe needs at least its amounts and nothing it doesn't use")
    void aRecipeNeedsItsAmountsAndNothingElse() {
        assertTrue(steelRecipe.matches(slots(bench.stack(coal, 1), bench.stack(iron, 2))));
        assertTrue(steelRecipe.matches(slots(bench.stack(iron, 1), bench.stack(iron, 5), bench.stack(coal, 3),
                RecipeBench.air(), RecipeBench.unknown())));
        assertFalse(steelRecipe.matches(slots(bench.stack(iron, 1), bench.stack(coal, 1))));
        assertFalse(steelRecipe.matches(slots(bench.stack(iron, 2), bench.stack(coal, 1), bench.stack(stone, 1))));
    }

    @Test
    @DisplayName("smelting takes the recipe's amounts and leaves the rest")
    void smeltingTakesTheRecipesAmounts() {
        registry.registerRecipe(new NamespacedKey("core", "steel"), steelRecipe);
        final ItemStack irons = bench.stack(iron, 5);
        final ItemStack stones = bench.stack(stone, 1);
        final Map<Integer, ItemInstance> matrix = new HashMap<>(Map.of(0, bench.instance(irons),
                1, bench.instance(bench.stack(coal, 1)), 2, bench.instance(stones)));

        final SmeltingResult result = service.executeRecipe(steelRecipe, matrix);

        assertSame(steel, result.getPrimaryResult().getAlloyType());
        assertEquals(250, result.getTotalMillibuckets());
        assertEquals(Set.of(0, 2), matrix.keySet());
        assertEquals(3, irons.getAmount());
        assertEquals(1, stones.getAmount());
    }

    @Test
    @DisplayName("the recipe takes the alloy's melting point unless it sets its own")
    void theTemperatureDefaultsToTheAlloys() {
        assertEquals(1200f, steelRecipe.getMinimumTemperature());
        assertEquals(1500f, SmeltingRecipeBuilder.create().addIngredient(iron, 1).setPrimaryResult(steel, 10)
                .setMinimumTemperature(1500f).build(bench.factory()).getMinimumTemperature());
        assertEquals(RecipeType.SMELTING, steelRecipe.getType());
        assertSame(steelRecipe.createResult(), steelRecipe.previewResult());
        assertEquals(Set.of(iron, coal), steelRecipe.getIngredientTypes());
        assertEquals(2, steelRecipe.getIngredients().size());
    }

    @Test
    @DisplayName("a recipe without ingredients, without a result, or with non-positive amounts is refused")
    void anIncompleteRecipeIsRefused() {
        assertThrows(IllegalStateException.class,
                () -> SmeltingRecipeBuilder.create().setPrimaryResult(steel, 10).build(bench.factory()));
        assertThrows(IllegalStateException.class,
                () -> SmeltingRecipeBuilder.create().addIngredient(iron, 1).build(bench.factory()));
        assertThrows(IllegalArgumentException.class, () -> SmeltingRecipeBuilder.create().addIngredient(iron, 0));
        assertThrows(IllegalArgumentException.class, () -> SmeltingRecipeBuilder.create().setPrimaryResult(steel, 0));
    }

    @Test
    @DisplayName("the registry knows which items can be smelted and which recipes use them")
    void theRegistryKnowsSmeltableItems() {
        final SmeltingRecipe bronzeRecipe = SmeltingRecipeBuilder.create().addIngredient(coal, 4)
                .setPrimaryResult(bronze, 100).build(bench.factory());
        final NamespacedKey key = new NamespacedKey("core", "steel");

        registry.registerRecipe(key, steelRecipe);
        registry.registerRecipe(new NamespacedKey("core", "bronze"), bronzeRecipe);

        verify(registries).register(new NamespacedKey("betterpvp", "smelting"), registry);
        assertEquals(Optional.of(steelRecipe), registry.getRecipe(key));
        assertEquals(Set.of(iron, coal), registry.getSmeltableItems());
        assertEquals(Set.of(steelRecipe, bronzeRecipe), Set.copyOf(registry.getRecipesUsingItem(coal)));
        assertEquals(List.of(steelRecipe), registry.getRecipesUsingItem(iron));
        assertTrue(service.canBeSmelted(bench.stack(iron, 1)));
        assertFalse(service.canBeSmelted(bench.stack(stone, 1)));
        assertFalse(service.canBeSmelted(RecipeBench.unknown()));
        assertFalse(service.canBeSmelted(RecipeBench.air()));
        assertTrue(service.canAllBeSmelted(List.of(bench.instance(bench.stack(iron, 1)))));
        assertFalse(service.canAllBeSmelted(List.of(bench.instance(bench.stack(iron, 1)),
                bench.instance(bench.stack(stone, 1)))));
    }

    @Test
    @DisplayName("the service finds every recipe the furnace contents fit")
    void theServiceFindsRecipes() {
        final SmeltingRecipe ironOnly = SmeltingRecipeBuilder.create().addIngredient(iron, 1)
                .setPrimaryResult(bronze, 50).build(bench.factory());
        registry.registerRecipe(new NamespacedKey("core", "steel"), steelRecipe);
        registry.registerRecipe(new NamespacedKey("core", "iron"), ironOnly);

        final Map<Integer, ItemStack> furnace = slots(bench.stack(iron, 2));
        assertEquals(Optional.of(ironOnly), service.findMatchingRecipe(furnace));
        assertEquals(List.of(ironOnly), service.getPossibleRecipes(furnace));
        assertTrue(service.hasValidSmeltingItems(slots(RecipeBench.air(), bench.stack(iron, 1))));
        assertFalse(service.hasValidSmeltingItems(slots(bench.stack(stone, 1))));
    }

    @Test
    @DisplayName("liquid alloy pours together only with the same alloy, and never by a negative amount")
    void liquidAlloyPoursTogether() {
        final LiquidAlloy pool = new LiquidAlloy(steel, 100);

        pool.add(new LiquidAlloy(steel, 50));
        pool.add(0);

        assertEquals(150, pool.getMillibuckets());
        assertEquals("Molten Steel", pool.getName());
        assertEquals("150mB of Molten Steel", pool.toString());
        assertThrows(IllegalArgumentException.class, () -> pool.add(new LiquidAlloy(bronze, 1)));
        assertThrows(IllegalArgumentException.class, () -> pool.add(-1));
        assertThrows(IllegalArgumentException.class, () -> new LiquidAlloy(steel, 0));
    }

    @Test
    @DisplayName("alloys are looked up by name, and two alloys of a class with one name are equal")
    void alloysAreLookedUpByName() {
        final AlloyRegistry alloys = new AlloyRegistry();
        alloys.registerAlloy(steel);
        alloys.registerAlloy(bronze);

        assertSame(steel, alloys.getByName("Steel"));
        assertEquals(Optional.empty(), alloys.findByName("Tin"));
        assertThrows(IllegalArgumentException.class, () -> alloys.getByName("Tin"));
        assertTrue(alloys.isRegistered("Bronze"));
        assertEquals(Set.of("Steel", "Bronze"), alloys.getAlloyNames());
        assertEquals(Set.of(steel, bronze), alloys.getAlloys());
        assertEquals(2, alloys.getRegisteredCount());

        final Alloy sameName = new TestAlloy("Steel", 1f);
        assertEquals(new TestAlloy("Steel", 5f), sameName);
        assertEquals(sameName.hashCode(), new TestAlloy("Steel", 5f).hashCode());
        assertNotEquals(steel, sameName);
        assertEquals("Steel", steel.toString());

        alloys.clear();
        assertEquals(0, alloys.getRegisteredCount());
    }

    private static Alloy alloy(String name, float meltingPoint) {
        return new Alloy(name, name.toLowerCase(), mock(BaseItem.class), Color.GRAY, meltingPoint) {
        };
    }

    private static final class TestAlloy extends Alloy {
        TestAlloy(String name, float meltingPoint) {
            super(name, name.toLowerCase(), mock(BaseItem.class), Color.GRAY, meltingPoint);
        }
    }
}
