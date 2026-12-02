package me.mykindos.betterpvp.core.recipe.crafting;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static me.mykindos.betterpvp.core.recipe.RecipeBench.slots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Shapeless recipes need one filled cell per ingredient, in any cells")
class ShapelessCraftingRecipeTest {

    private final RecipeBench bench = new RecipeBench();
    private final BaseItem oak = mock(BaseItem.class);
    private final BaseItem birch = mock(BaseItem.class);
    private final BaseItem flint = mock(BaseItem.class);
    private final BaseItem torch = mock(BaseItem.class);
    private final RecipeIngredient anyPlank = new RecipeIngredient(List.of(oak, birch), 1);
    private final RecipeIngredient oakOnly = new RecipeIngredient(oak, 1);
    private final ShapelessCraftingRecipe recipe = new ShapelessCraftingRecipe(torch,
            Map.of(0, anyPlank, 1, oakOnly, 2, new RecipeIngredient(flint, 1)), bench.factory(), false);

    @Test
    @DisplayName("the ingredients match in any cells, empty cells and air ignored")
    void theIngredientsMatchInAnyCells() {
        final Map<Integer, ItemStack> items = new HashMap<>(Map.of(8, bench.stack(flint, 1), 2, bench.stack(oak, 1),
                5, bench.stack(birch, 1), 0, RecipeBench.air()));
        items.put(1, null);

        assertTrue(recipe.matches(items));
    }

    @Test
    @DisplayName("the narrowest ingredient claims its cell first, so a broad one can't steal it")
    void theNarrowestIngredientClaimsFirst() {
        // Oak sits in the first cell. Were the any-plank ingredient matched first it would take the oak and leave
        // birch for the oak-only ingredient.
        assertTrue(recipe.matches(slots(bench.stack(oak, 1), bench.stack(birch, 1), bench.stack(flint, 1))));
    }

    @Test
    @DisplayName("one cell too many or too few, or an item no ingredient takes, doesn't match")
    void wrongCellsDontMatch() {
        assertFalse(recipe.matches(slots(bench.stack(oak, 1), bench.stack(birch, 1))));
        assertFalse(recipe.matches(slots(bench.stack(oak, 1), bench.stack(birch, 1), bench.stack(flint, 1),
                bench.stack(flint, 1))));
        assertFalse(recipe.matches(slots(bench.stack(birch, 1), bench.stack(birch, 1), bench.stack(flint, 1))));
        assertFalse(recipe.matches(slots(bench.stack(oak, 1), bench.stack(birch, 1), RecipeBench.unknown())));
    }

    @Test
    @DisplayName("crafting takes one from each claimed cell and keeps the rest of a stack")
    void craftingTakesFromEachCell() {
        final ItemStack oaks = bench.stack(oak, 3);
        final Map<Integer, ItemInstance> matrix = new HashMap<>(Map.of(0, bench.instance(oaks),
                4, bench.instance(bench.stack(birch, 1)), 8, bench.instance(bench.stack(flint, 1))));

        final List<Integer> consumed = recipe.consumeIngredients(matrix, bench.factory());

        assertEquals(Set.of(0, 4, 8), Set.copyOf(consumed));
        assertEquals(Set.of(0), matrix.keySet());
        assertEquals(2, oaks.getAmount());
    }

    @Test
    @DisplayName("an ingredient kept on craft claims its cell without using it up")
    void aKeptIngredientIsNotUsedUp() {
        final BaseItem shears = mock(BaseItem.class);
        final ShapelessCraftingRecipe cutting = new ShapelessCraftingRecipe(torch,
                Map.of(0, new RecipeIngredient(shears, 1, false), 1, new RecipeIngredient(oak, 1)), bench.factory(),
                true);
        final Map<Integer, ItemInstance> matrix = new HashMap<>(Map.of(2, bench.instance(bench.stack(shears, 1)),
                6, bench.instance(bench.stack(oak, 1))));

        assertEquals(List.of(6), cutting.consumeIngredients(matrix, bench.factory()));
        assertEquals(Set.of(2), matrix.keySet());
        assertTrue(cutting.needsBlueprint());
    }

    @Test
    @DisplayName("the result comes from the factory and it is a shapeless recipe")
    void theResultComesFromTheFactory() {
        final ItemInstance made = mock(ItemInstance.class);
        final ItemInstance preview = mock(ItemInstance.class);
        when(bench.factory().create(torch)).thenReturn(made);
        when(bench.factory().createPreview(torch)).thenReturn(preview);

        assertSame(made, recipe.createResult());
        assertSame(preview, recipe.previewResult());
        assertFalse(recipe.needsBlueprint());
        assertEquals(RecipeType.SHAPELESS_CRAFTING, recipe.getType());
    }
}
