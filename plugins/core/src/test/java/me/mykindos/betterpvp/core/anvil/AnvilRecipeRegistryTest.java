package me.mykindos.betterpvp.core.anvil;

import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static me.mykindos.betterpvp.core.recipe.RecipeBench.slots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@DisplayName("The anvil recipe registry finds recipes by contents, ingredient and result")
class AnvilRecipeRegistryTest {

    private static final NamespacedKey BLADE_KEY = new NamespacedKey("core", "blade");
    private static final NamespacedKey PLATE_KEY = new NamespacedKey("core", "plate");

    private final RecipeBench bench = new RecipeBench();
    private final RecipeRegistries registries = mock(RecipeRegistries.class);
    private final AnvilRecipeRegistry registry = new AnvilRecipeRegistry(registries, mock(ItemAccessService.class));
    private final BaseItem ingot = mock(BaseItem.class);
    private final BaseItem handle = mock(BaseItem.class);
    private final BaseItem blade = mock(BaseItem.class);
    private final BaseItem plate = mock(BaseItem.class);
    private final BaseItem scrap = mock(BaseItem.class);
    private final AnvilRecipe bladeRecipe = new AnvilRecipe(Map.of(ingot, 2, handle, 1), blade, List.of(scrap), 3,
            bench.factory());
    private final AnvilRecipe plateRecipe = new AnvilRecipe(Map.of(ingot, 4), plate, 4, bench.factory());

    @Test
    @DisplayName("it registers itself with the recipe registries as betterpvp:anvil")
    void itRegistersItself() {
        verify(registries).register(new NamespacedKey("betterpvp", "anvil"), registry);
    }

    @Test
    @DisplayName("the contents of the anvil pick the recipe they match")
    void contentsPickTheirRecipe() {
        registry.registerRecipe(BLADE_KEY, bladeRecipe);
        registry.registerRecipe(PLATE_KEY, plateRecipe);

        assertEquals(Optional.of(bladeRecipe), registry.findRecipe(slots(bench.stack(ingot, 2), bench.stack(handle, 1))));
        assertEquals(Optional.of(plateRecipe), registry.findRecipe(slots(bench.stack(ingot, 4))));
        assertFalse(registry.hasRecipe(slots(bench.stack(handle, 1))));
    }

    @Test
    @DisplayName("recipes can be looked up by key, ingredient or result, secondaries included")
    void recipesCanBeLookedUp() {
        registry.registerRecipe(BLADE_KEY, bladeRecipe);
        registry.registerRecipe(PLATE_KEY, plateRecipe);

        assertEquals(Optional.of(plateRecipe), registry.getRecipe(PLATE_KEY));
        assertEquals(Set.of(bladeRecipe, plateRecipe), Set.copyOf(registry.findRecipesWithIngredient(ingot)));
        assertEquals(List.of(bladeRecipe), registry.findRecipesWithIngredient(handle));
        assertEquals(List.of(bladeRecipe), registry.findRecipesWithResult(scrap));
        assertEquals(List.of(plateRecipe), registry.findRecipesWithResult(plate));
        assertEquals(2, registry.getRecipeCount());
        assertEquals(Set.of(bladeRecipe, plateRecipe), registry.getRecipes());
    }

    @Test
    @DisplayName("registering under a used key replaces the old recipe")
    void aUsedKeyIsReplaced() {
        registry.registerRecipe(BLADE_KEY, bladeRecipe);
        registry.registerRecipe(BLADE_KEY, plateRecipe);

        assertEquals(Optional.of(plateRecipe), registry.getRecipe(BLADE_KEY));
        assertEquals(1, registry.getRecipeCount());
    }

    @Test
    @DisplayName("clearing leaves no recipes")
    void clearingLeavesNone() {
        registry.registerRecipe(BLADE_KEY, bladeRecipe);

        registry.clear();

        assertEquals(0, registry.getRecipeCount());
        assertTrue(registry.getRecipe(BLADE_KEY).isEmpty());
    }
}
