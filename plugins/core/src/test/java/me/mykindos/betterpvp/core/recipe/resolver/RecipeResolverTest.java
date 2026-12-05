package me.mykindos.betterpvp.core.recipe.resolver;

import me.mykindos.betterpvp.core.anvil.AnvilRecipe;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipe;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeResult;
import me.mykindos.betterpvp.core.imbuement.StandardImbuementRecipe;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.metal.casting.CastingMold;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipe;
import me.mykindos.betterpvp.core.recipe.Recipe;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.ShapelessCraftingRecipe;
import me.mykindos.betterpvp.core.recipe.smelting.Alloy;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipe;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Recipe lookups filter by result, ingredient and what a player carries")
class RecipeResolverTest {

    private final RecipeBench bench = new RecipeBench();
    private final BaseItem gold = mock(BaseItem.class);
    private final BaseItem stick = mock(BaseItem.class);
    private final BaseItem axe = mock(BaseItem.class);
    private final BaseItem block = mock(BaseItem.class);
    private final ShapedCraftingRecipe axeRecipe = new ShapedCraftingRecipe.Builder(axe,
            new String[]{"GG", "SG", "S "}, bench.factory())
            .setIngredient('G', new RecipeIngredient(gold, 1))
            .setIngredient('S', new RecipeIngredient(stick, 1))
            .build();
    private final ShapelessCraftingRecipe blockRecipe = new ShapelessCraftingRecipe(block,
            Map.of(0, new RecipeIngredient(gold, 4)), bench.factory(), false);

    @Test
    @DisplayName("a lookup returns the recipes every parameter accepts, cached until invalidated")
    @SuppressWarnings("unchecked")
    void aLookupFiltersAndCaches() {
        final RecipeRegistry<CraftingRecipe> registry = mock(RecipeRegistry.class);
        when(registry.getRecipes()).thenReturn(Set.of(axeRecipe, blockRecipe));
        final RecipeResolver<CraftingRecipe> resolver = new RecipeResolver<>(registry);

        assertEquals(List.of(axeRecipe), resolver.lookup(new ExactResultParameter(axe)).join());
        assertEquals(Set.of(axeRecipe, blockRecipe),
                new HashSet<>(resolver.lookup(new ExactIngredientParameter(gold)).join()));
        assertEquals(List.of(), resolver.lookup(new ExactIngredientParameter(gold), new ExactResultParameter(stick))
                .join());

        resolver.lookup(new ExactResultParameter(axe)).join().clear();
        assertEquals(List.of(axeRecipe), resolver.lookup(new ExactResultParameter(axe)).join());
        verify(registry, times(3)).getRecipes();

        resolver.invalidate();
        resolver.lookup(new ExactResultParameter(axe)).join();
        resolver.coldLookup(new ExactResultParameter(axe)).join();
        verify(registry, times(5)).getRecipes();
    }

    @Test
    @DisplayName("a recipe that throws or isn't listed is left out, and the others are still found")
    @SuppressWarnings("unchecked")
    void aBrokenOrUnlistedRecipeDoesntHideTheRest() {
        final CraftingRecipe broken = mock(CraftingRecipe.class);
        final AtomicBoolean blockListed = new AtomicBoolean(false);
        final ShapelessCraftingRecipe hidden = spy(blockRecipe);
        doAnswer(invocation -> blockListed.get()).when(hidden).isListed();
        final RecipeRegistry<CraftingRecipe> registry = mock(RecipeRegistry.class);
        when(registry.getRecipes()).thenReturn(Set.of(axeRecipe, broken, hidden));
        final RecipeResolver<CraftingRecipe> resolver = new RecipeResolver<>(registry);
        final LookupParameter any = recipe -> {
            if (recipe == broken) {
                throw new IllegalArgumentException("Invalid rune recipe items");
            }
            return true;
        };

        assertEquals(List.of(axeRecipe), resolver.lookup(any).join());
        assertEquals(List.of(axeRecipe), resolver.coldLookup(any).join());

        // Whether a recipe is listed is asked again on a cached lookup
        blockListed.set(true);
        assertEquals(Set.of(axeRecipe, hidden), new HashSet<>(resolver.lookup(any).join()));
        verify(registry, times(2)).getRecipes();
    }

    @Test
    @DisplayName("a lookup needs at least one parameter")
    @SuppressWarnings("unchecked")
    void aLookupNeedsAParameter() {
        final RecipeResolver<CraftingRecipe> resolver = new RecipeResolver<>(mock(RecipeRegistry.class));

        assertThrows(IllegalArgumentException.class, resolver::lookup);
        assertThrows(IllegalArgumentException.class, resolver::coldLookup);
    }

    @Test
    @DisplayName("the exact result is read from each kind of recipe, and smelting never has one")
    void theExactResultIsReadFromEachKind() {
        final CastingMoldRecipe casting = new CastingMoldRecipe(mock(CastingMold.class), 100, mock(Alloy.class), gold,
                bench.factory());
        final AnvilRecipe anvil = new AnvilRecipe(Map.of(gold, 1), axe, 1, bench.factory());
        final StandardImbuementRecipe imbuement = new StandardImbuementRecipe(Map.of(gold, 1), block, bench.factory());
        final ImbuementRecipe socketing = mock(ImbuementRecipe.class);
        final ItemInstance socketed = mock(ItemInstance.class);
        when(socketed.getBaseItem()).thenReturn(stick);
        when(socketing.previewResult()).thenReturn(new ImbuementRecipeResult(socketed));
        final CraftingRecipe vanilla = mock(CraftingRecipe.class);
        final ItemInstance vanillaResult = mock(ItemInstance.class);
        when(vanillaResult.getBaseItem()).thenReturn(stick);
        when(vanilla.previewResult()).thenReturn(vanillaResult);

        assertTrue(new ExactResultParameter(gold).test(casting));
        assertTrue(new ExactResultParameter(axe).test(anvil));
        assertTrue(new ExactResultParameter(block).test(imbuement));
        assertTrue(new ExactResultParameter(stick).test(socketing));
        assertTrue(new ExactResultParameter(stick).test(vanilla));
        assertTrue(new ExactResultParameter(block).test(blockRecipe));
        assertFalse(new ExactResultParameter(gold).test(mock(SmeltingRecipe.class)));
        assertThrows(IllegalArgumentException.class, () -> new ExactResultParameter(gold).test(mock(Recipe.class)));
        assertEquals(new ExactResultParameter(gold), new ExactResultParameter(gold));
    }

    @Test
    @DisplayName("a player has the ingredients when their inventory adds up to every cell")
    void aPlayerHasTheIngredientsWhenTheyAddUp() {
        assertTrue(carrying(bench.stack(gold, 2), null, bench.stack(gold, 1), bench.stack(stick, 2)).test(axeRecipe));
        assertFalse(carrying(bench.stack(gold, 2), bench.stack(stick, 2)).test(axeRecipe));
        assertFalse(carrying(bench.stack(gold, 3)).test(axeRecipe));
        assertTrue(carrying(bench.stack(gold, 4)).test(blockRecipe));
        assertFalse(carrying(bench.stack(gold, 4)).test(new AnvilRecipe(Map.of(gold, 1), axe, 1, bench.factory())));
    }

    @Test
    @DisplayName("taking a craft's ingredients removes them from the stacks, or touches nothing if short")
    void removingTakesOneCraftsWorth() {
        final HasIngredientsParameter parameter = carrying();
        final ItemStack[] contents = {bench.stack(gold, 5), bench.stack(stick, 3)};

        assertTrue(parameter.removeMatching(axeRecipe, contents));
        assertEquals(2, contents[0].getAmount());
        assertEquals(1, contents[1].getAmount());

        assertFalse(parameter.removeMatching(axeRecipe, contents));
        assertEquals(2, contents[0].getAmount());

        final ItemStack[] exact = {bench.stack(gold, 4)};
        assertTrue(parameter.removeMatching(blockRecipe, exact));
        assertArrayEquals(new ItemStack[]{null}, exact);
    }

    @Test
    @DisplayName("bulk taking takes several crafts' worth, or nothing if any craft falls short")
    void bulkTakingIsAllOrNothing() {
        final HasIngredientsParameter parameter = carrying();
        final ItemStack[] contents = {bench.stack(gold, 9)};

        assertFalse(parameter.removeMatchingBulk(blockRecipe, contents, 3));
        assertEquals(9, contents[0].getAmount());

        assertTrue(parameter.removeMatchingBulk(blockRecipe, contents, 2));
        assertEquals(1, contents[0].getAmount());
        assertThrows(IllegalArgumentException.class, () -> parameter.removeMatchingBulk(blockRecipe, contents, 0));
    }

    private HasIngredientsParameter carrying(ItemStack... inventory) {
        final Player player = mock(Player.class);
        final PlayerInventory playerInventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(playerInventory);
        when(playerInventory.getStorageContents()).thenReturn(inventory);
        return new HasIngredientsParameter(player, bench.factory());
    }
}
