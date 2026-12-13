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
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Shaped recipes match their pattern anywhere in the grid, mirrored too")
class ShapedCraftingRecipeTest {

    private final RecipeBench bench = new RecipeBench();
    private final BaseItem gold = mock(BaseItem.class);
    private final BaseItem stick = mock(BaseItem.class);
    private final BaseItem axe = mock(BaseItem.class);

    // GG
    // SG
    // S
    private final ShapedCraftingRecipe axeRecipe = new ShapedCraftingRecipe.Builder(axe,
            new String[]{"GG", "SG", "S "}, bench.factory())
            .setIngredient('G', new RecipeIngredient(gold, 1))
            .setIngredient('S', new RecipeIngredient(stick, 1))
            .build();

    @Test
    @DisplayName("the pattern matches where it was drawn, shifted along, and mirrored")
    void thePatternMatchesShiftedAndMirrored() {
        assertTrue(axeRecipe.matches(grid(0, gold, 1, gold, 3, stick, 4, gold, 6, stick)));
        assertTrue(axeRecipe.matches(grid(1, gold, 2, gold, 4, stick, 5, gold, 7, stick)));
        assertTrue(axeRecipe.matches(grid(0, gold, 1, gold, 3, gold, 4, stick, 7, stick)));
        assertEquals(2, axeRecipe.getWidth());
        assertEquals(3, axeRecipe.getHeight());
    }

    @Test
    @DisplayName("a missing ingredient, a wrong one or anything in an empty cell spoils it")
    void anythingOffThePatternSpoilsIt() {
        assertFalse(axeRecipe.matches(grid(0, gold, 1, gold, 3, stick, 4, gold)));
        assertFalse(axeRecipe.matches(grid(0, gold, 1, stick, 3, stick, 4, gold, 6, stick)));
        assertFalse(axeRecipe.matches(grid(0, gold, 1, gold, 3, stick, 4, gold, 6, stick, 8, stick)));
        assertFalse(axeRecipe.matches(grid(0, gold, 1, gold, 3, stick, 4, gold, 6, stick, 7, stick)));
    }

    @Test
    @DisplayName("air counts as empty, and an unknown item doesn't count as an ingredient")
    void airIsEmptyAndUnknownIsNotAnIngredient() {
        final Map<Integer, ItemStack> items = grid(0, gold, 1, gold, 3, stick, 4, gold, 6, stick);
        items.put(8, RecipeBench.air());
        assertTrue(axeRecipe.matches(items));

        final Map<Integer, ItemStack> unknown = grid(0, gold, 1, gold, 3, stick, 4, gold);
        unknown.put(6, RecipeBench.unknown());
        assertFalse(axeRecipe.matches(unknown));
    }

    @Test
    @DisplayName("a cell needing several items needs a stack that big")
    void aCellNeedingSeveralItemsNeedsABigStack() {
        final ShapedCraftingRecipe block = new ShapedCraftingRecipe.Builder(axe, new String[]{"G"}, bench.factory())
                .setIngredient('G', new RecipeIngredient(gold, 4))
                .build();

        assertTrue(block.matches(Map.of(8, bench.stack(gold, 4))));
        assertFalse(block.matches(Map.of(8, bench.stack(gold, 3))));
    }

    @Test
    @DisplayName("crafting takes each cell's amount and leaves the rest of the stack")
    void craftingTakesEachCellsAmount() {
        final ItemStack bigGold = bench.stack(gold, 5);
        final Map<Integer, ItemInstance> matrix = instances(Map.of(0, bigGold, 1, bench.stack(gold, 1),
                3, bench.stack(stick, 1), 4, bench.stack(gold, 1), 6, bench.stack(stick, 1)));

        final List<Integer> consumed = axeRecipe.consumeIngredients(matrix, bench.factory());

        assertEquals(Set.of(0, 1, 3, 4, 6), Set.copyOf(consumed));
        assertEquals(Set.of(0), matrix.keySet());
        assertEquals(4, bigGold.getAmount());
    }

    @Test
    @DisplayName("a mirrored, shifted craft takes from the cells it was laid out in")
    void aMirroredCraftTakesFromItsCells() {
        final Map<Integer, ItemInstance> matrix = instances(Map.of(1, bench.stack(gold, 1), 2, bench.stack(gold, 1),
                4, bench.stack(gold, 1), 5, bench.stack(stick, 1), 8, bench.stack(stick, 1)));

        final List<Integer> consumed = axeRecipe.consumeIngredients(matrix, bench.factory());

        assertEquals(Set.of(1, 2, 4, 5, 8), Set.copyOf(consumed));
        assertTrue(matrix.isEmpty());
    }

    @Test
    @DisplayName("a tool ingredient that isn't consumed stays, and a grid that doesn't match loses nothing")
    void keptIngredientsAndMismatchesLoseNothing() {
        final BaseItem hammer = mock(BaseItem.class);
        final ShapedCraftingRecipe recipe = new ShapedCraftingRecipe.Builder(axe, new String[]{"HG"}, bench.factory())
                .setIngredient('H', new RecipeIngredient(hammer, 1, false))
                .setIngredient('G', new RecipeIngredient(gold, 1))
                .build();
        final Map<Integer, ItemInstance> matrix = instances(Map.of(3, bench.stack(hammer, 1), 4, bench.stack(gold, 1)));

        assertEquals(List.of(4), recipe.consumeIngredients(matrix, bench.factory()));
        assertEquals(Set.of(3), matrix.keySet());

        final Map<Integer, ItemInstance> wrong = instances(Map.of(0, bench.stack(stick, 1)));
        assertEquals(List.of(), recipe.consumeIngredients(wrong, bench.factory()));
        assertEquals(Set.of(0), wrong.keySet());
    }

    @Test
    @DisplayName("the customizer shapes both the preview and the made item")
    @SuppressWarnings("unchecked")
    void theCustomizerShapesBothResults() {
        final Consumer<ItemInstance> customizer = mock(Consumer.class);
        final ShapedCraftingRecipe recipe = new ShapedCraftingRecipe.Builder(axe, customizer, new String[]{"G"},
                bench.factory()).setIngredient('G', new RecipeIngredient(gold, 1)).needsBlueprint().build();
        final ItemInstance made = mock(ItemInstance.class);
        final ItemInstance preview = mock(ItemInstance.class);
        when(bench.factory().create(axe)).thenReturn(made);
        when(bench.factory().createPreview(axe)).thenReturn(preview);

        assertSame(made, recipe.createResult());
        assertSame(preview, recipe.previewResult());
        verify(customizer).accept(made);
        verify(customizer).accept(preview);
        assertTrue(recipe.needsBlueprint());
        assertFalse(axeRecipe.needsBlueprint());
        assertEquals(RecipeType.SHAPED_CRAFTING, recipe.getType());
    }

    @Test
    @DisplayName("a pattern bigger than the grid is refused")
    void aPatternBiggerThanTheGridIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> new ShapedCraftingRecipe.Builder(axe, new String[]{"G", "G", "G", "G"}, bench.factory()));
        assertThrows(IllegalArgumentException.class,
                () -> new ShapedCraftingRecipe.Builder(axe, new String[]{"GGGG"}, bench.factory()));
    }

    private Map<Integer, ItemStack> grid(Object... slotsAndItems) {
        final Map<Integer, ItemStack> grid = new HashMap<>();
        for (int i = 0; i < slotsAndItems.length; i += 2) {
            grid.put((Integer) slotsAndItems[i], bench.stack((BaseItem) slotsAndItems[i + 1], 1));
        }
        return grid;
    }

    private Map<Integer, ItemInstance> instances(Map<Integer, ItemStack> stacks) {
        final Map<Integer, ItemInstance> matrix = new HashMap<>();
        stacks.forEach((slot, stack) -> matrix.put(slot, bench.instance(stack)));
        return matrix;
    }
}
