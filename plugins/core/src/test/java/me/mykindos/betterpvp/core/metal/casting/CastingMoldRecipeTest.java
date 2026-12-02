package me.mykindos.betterpvp.core.metal.casting;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import me.mykindos.betterpvp.core.recipe.smelting.Alloy;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Casting molds take one alloy each and fill into their result")
class CastingMoldRecipeTest {

    private final RecipeBench bench = new RecipeBench();
    private final CastingMold ingotMold = mock(CastingMold.class);
    private final CastingMold swordMold = mock(CastingMold.class);
    private final Alloy steel = mock(Alloy.class);
    private final Alloy runesteel = mock(Alloy.class);
    private final BaseItem steelIngot = mock(BaseItem.class);
    private final BaseItem runesteelIngot = mock(BaseItem.class);
    private final CastingMoldRecipe steelIngots = new CastingMoldRecipe(ingotMold, 1000, steel, steelIngot, bench.factory());
    private final CastingMoldRecipe runesteelIngots = new CastingMoldRecipe(ingotMold, 1000, runesteel, runesteelIngot,
            bench.factory());

    @Test
    @DisplayName("a recipe fits its own mold and accepts only its own alloy")
    void aRecipeFitsItsMoldAndAlloy() {
        assertTrue(steelIngots.matches(ingotMold));
        assertFalse(steelIngots.matches(swordMold));
        assertTrue(steelIngots.acceptsAlloy(steel));
        assertFalse(steelIngots.acceptsAlloy(runesteel));
    }

    @Test
    @DisplayName("it matches contents holding its mold, whatever else is there")
    void itMatchesContentsHoldingItsMold() {
        assertTrue(steelIngots.matches(slots(bench.stack(ingotMold, 1))));
        assertTrue(steelIngots.matches(slots(bench.stack(steelIngot, 4), bench.stack(ingotMold, 1),
                RecipeBench.unknown())));
        assertFalse(steelIngots.matches(slots(bench.stack(swordMold, 1))));
        assertFalse(steelIngots.matches(slots()));
    }

    @Test
    @DisplayName("filling a mold consumes nothing and makes the result")
    void fillingMakesTheResult() {
        final ItemInstance ingot = mock(ItemInstance.class);
        when(bench.factory().create(steelIngot)).thenReturn(ingot);
        final ItemInstance preview = mock(ItemInstance.class);
        when(bench.factory().createPreview(steelIngot)).thenReturn(preview);

        assertSame(ingot, steelIngots.createResult());
        assertSame(preview, steelIngots.previewResult());
        assertEquals(List.of(), steelIngots.consumeIngredients(slots(ingot), bench.factory()));
        assertSame(ingotMold, steelIngots.getIngredients().get(0).getBaseItem());
        assertEquals(RecipeType.SMELTING, steelIngots.getType());
    }

    @Test
    @DisplayName("the registry picks the recipe for a mold and an alloy")
    void theRegistryPicksByMoldAndAlloy() {
        final RecipeRegistries registries = mock(RecipeRegistries.class);
        final CastingMoldRecipeRegistry registry = new CastingMoldRecipeRegistry(registries);
        final NamespacedKey steelKey = new NamespacedKey("core", "steel_ingot");
        when(steel.getName()).thenReturn("Steel");
        when(runesteel.getName()).thenReturn("Runesteel");

        registry.registerRecipe(steelKey, steelIngots);
        registry.registerRecipe(new NamespacedKey("core", "runesteel_ingot"), runesteelIngots);

        verify(registries).register(new NamespacedKey("betterpvp", "casting_mold"), registry);
        assertEquals(Optional.of(steelIngots), registry.getRecipe(steelKey));
        assertEquals(Set.of(steelIngots, runesteelIngots), Set.copyOf(registry.findRecipes(ingotMold)));
        assertEquals(Optional.of(runesteelIngots), registry.findRecipeForAlloy(ingotMold, runesteel));
        assertEquals(Optional.empty(), registry.findRecipeForAlloy(swordMold, steel));
        assertTrue(registry.hasRecipe(ingotMold));
        assertFalse(registry.hasRecipe(swordMold));
        assertEquals(2, registry.getRecipeCount());
        assertEquals(Set.of(steelIngots, runesteelIngots), registry.getRecipes());

        registry.registerRecipe(steelKey, runesteelIngots);
        assertEquals(Optional.of(runesteelIngots), registry.getRecipe(steelKey));

        registry.clear();
        assertEquals(0, registry.getRecipeCount());
    }
}
