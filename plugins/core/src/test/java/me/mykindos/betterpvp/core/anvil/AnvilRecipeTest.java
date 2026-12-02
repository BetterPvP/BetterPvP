package me.mykindos.betterpvp.core.anvil;

import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.core.recipe.RecipeBench.slots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Anvil recipes match by item, not by slot")
class AnvilRecipeTest {

    private final RecipeBench bench = new RecipeBench();
    private final BaseItem ingot = mock(BaseItem.class);
    private final BaseItem handle = mock(BaseItem.class);
    private final BaseItem blade = mock(BaseItem.class);
    private final BaseItem scrap = mock(BaseItem.class);
    private final AnvilRecipe recipe = new AnvilRecipe(Map.of(ingot, 3, handle, 1), blade, List.of(scrap), 5,
            bench.factory());

    @Test
    @DisplayName("the ingredients match in any slots, split over several stacks")
    void ingredientsMatchInAnySlots() {
        assertTrue(recipe.matches(slots(bench.stack(handle, 1), bench.stack(ingot, 3))));
        assertTrue(recipe.matches(slots(bench.stack(ingot, 1), bench.stack(handle, 1), bench.stack(ingot, 2))));
    }

    @Test
    @DisplayName("more than enough still matches, too little doesn't")
    void moreThanEnoughMatchesTooLittleDoesnt() {
        assertTrue(recipe.matches(slots(bench.stack(ingot, 10), bench.stack(handle, 1))));
        assertFalse(recipe.matches(slots(bench.stack(ingot, 2), bench.stack(handle, 1))));
        assertFalse(recipe.matches(slots(bench.stack(ingot, 3))));
    }

    @Test
    @DisplayName("an item the recipe doesn't use spoils the match")
    void aForeignItemSpoilsTheMatch() {
        assertFalse(recipe.matches(slots(bench.stack(ingot, 3), bench.stack(handle, 1), bench.stack(scrap, 1))));
    }

    @Test
    @DisplayName("empty slots, air and items the factory doesn't know are ignored")
    void emptyAirAndUnknownAreIgnored() {
        final Map<Integer, ItemStack> items = slots(bench.stack(ingot, 3), bench.stack(handle, 1),
                RecipeBench.air(), RecipeBench.unknown());
        items.put(9, null);

        assertTrue(recipe.matches(items));
    }

    @Test
    @DisplayName("consuming takes the recipe's amounts and leaves the rest on the anvil")
    void consumingTakesTheRecipesAmounts() {
        final ItemStack ingots = bench.stack(ingot, 5);
        final ItemStack handles = bench.stack(handle, 1);
        final ItemStack scraps = bench.stack(scrap, 2);
        final Map<Integer, ItemInstance> anvil = slots(bench.instance(ingots), bench.instance(handles),
                bench.instance(scraps));

        final List<Integer> consumed = recipe.consumeIngredients(anvil, bench.factory());

        assertEquals(Set.of(0, 1), Set.copyOf(consumed));
        assertEquals(2, ingots.getAmount());
        assertSame(bench.instance(ingots), anvil.get(0));
        assertFalse(anvil.containsKey(1));
        assertSame(bench.instance(scraps), anvil.get(2));
        assertEquals(2, scraps.getAmount());
    }

    @Test
    @DisplayName("consuming stops once a split ingredient is paid for")
    void consumingStopsOncePaid() {
        final Map<Integer, ItemInstance> anvil = slots(bench.instance(bench.stack(ingot, 2)),
                bench.instance(bench.stack(ingot, 2)), bench.instance(bench.stack(ingot, 2)),
                bench.instance(bench.stack(handle, 1)));

        recipe.consumeIngredients(anvil, bench.factory());

        final int ingotsLeft = anvil.values().stream()
                .filter(instance -> instance.getBaseItem() == ingot)
                .mapToInt(instance -> instance.createItemStack().getAmount())
                .sum();
        assertEquals(3, ingotsLeft);
    }

    @Test
    @DisplayName("the result is the primary item plus its secondaries, from the factory")
    void theResultComesFromTheFactory() {
        final ItemInstance made = mock(ItemInstance.class);
        final ItemInstance preview = mock(ItemInstance.class);
        when(made.getBaseItem()).thenReturn(blade);
        when(bench.factory().create(blade)).thenReturn(made);
        when(bench.factory().createPreview(blade)).thenReturn(preview);

        final AnvilRecipeResult result = recipe.createResult();
        assertSame(made, result.getPrimaryResult());
        assertEquals(List.of(blade, scrap), result.getAllBaseItems());
        assertTrue(result.hasSecondaryResults());
        assertEquals(1, result.getSecondaryResultCount());
        assertSame(preview, recipe.previewResult().getPrimaryResult());
    }

    @Test
    @DisplayName("it lists its ingredients and is an anvil recipe needing its hammer swings")
    void itDescribesItself() {
        assertEquals(Map.of(ingot, 3, handle, 1), recipe.getIngredients().values().stream()
                .collect(Collectors.toMap(RecipeIngredient::getBaseItem, RecipeIngredient::getAmount)));
        assertEquals(Set.of(ingot, handle), recipe.getIngredientTypes());
        assertEquals(RecipeType.ANVIL_CRAFTING, recipe.getType());
        assertEquals(5, recipe.getRequiredHammerSwings());
        assertTrue(new AnvilRecipe(Map.of(ingot, 1), blade, 1, bench.factory()).getSecondaryBaseItems().isEmpty());
    }

    @Test
    @DisplayName("a player may craft it only once it is registered, and then only if access allows")
    void craftingNeedsRegistrationAndAccess() {
        final Player player = mock(Player.class);
        assertThrows(IllegalStateException.class, () -> recipe.canCraft(player));

        final ItemAccessService access = mock(ItemAccessService.class);
        when(access.isAllowed(any(), any(), any(), any())).thenReturn(false);
        new AnvilRecipeRegistry(mock(RecipeRegistries.class), access).registerRecipe(new NamespacedKey("core", "blade"), recipe);

        assertFalse(recipe.canCraft(player));
        assertTrue(recipe.canCraft(null));
    }
}
