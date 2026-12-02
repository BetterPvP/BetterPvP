package me.mykindos.betterpvp.core.imbuement;

import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.core.recipe.RecipeBench.slots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Standard imbuement recipes need exactly their ingredients")
class StandardImbuementRecipeTest {

    private final RecipeBench bench = new RecipeBench();
    private final BaseItem essence = mock(BaseItem.class);
    private final BaseItem crystal = mock(BaseItem.class);
    private final BaseItem charm = mock(BaseItem.class);
    private final BaseItem dust = mock(BaseItem.class);
    private final StandardImbuementRecipe recipe = new StandardImbuementRecipe(Map.of(essence, 2, crystal, 1), charm,
            List.of(dust), bench.factory());

    @Test
    @DisplayName("the exact amounts match in any slots, split or not")
    void theExactAmountsMatch() {
        assertTrue(recipe.matches(slots(bench.stack(crystal, 1), bench.stack(essence, 2))));
        assertTrue(recipe.matches(slots(bench.stack(essence, 1), bench.stack(crystal, 1), bench.stack(essence, 1),
                RecipeBench.air())));
    }

    @Test
    @DisplayName("too many, too few or a foreign item doesn't match, unlike the anvil")
    void anythingElseDoesntMatch() {
        assertFalse(recipe.matches(slots(bench.stack(essence, 3), bench.stack(crystal, 1))));
        assertFalse(recipe.matches(slots(bench.stack(essence, 1), bench.stack(crystal, 1))));
        assertFalse(recipe.matches(slots(bench.stack(essence, 2), bench.stack(crystal, 1), bench.stack(dust, 1))));
        assertFalse(recipe.matches(slots(bench.stack(essence, 2), bench.stack(dust, 1))));
    }

    @Test
    @DisplayName("crafting consumes every item on the pedestal")
    void craftingConsumesEverything() {
        final Map<Integer, ItemInstance> pedestal = slots(bench.instance(bench.stack(essence, 5)),
                bench.instance(bench.stack(crystal, 1)), null);

        final List<Integer> consumed = recipe.consumeIngredients(pedestal, bench.factory());

        assertEquals(Set.of(0, 1), Set.copyOf(consumed));
        assertTrue(pedestal.values().stream().allMatch(item -> item == null));
    }

    @Test
    @DisplayName("the result comes from the factory, with its secondaries")
    void theResultComesFromTheFactory() {
        final ItemInstance made = mock(ItemInstance.class);
        when(made.getBaseItem()).thenReturn(charm);
        when(bench.factory().create(charm)).thenReturn(made);
        final ItemInstance preview = mock(ItemInstance.class);
        when(bench.factory().createPreview(charm)).thenReturn(preview);

        final ImbuementRecipeResult result = recipe.createResult();

        assertSame(made, result.getPrimaryResult());
        assertEquals(List.of(dust), result.getSecondaryResults());
        assertSame(preview, recipe.previewResult().getPrimaryResult());
        assertEquals(RecipeType.IMBUEMENT, recipe.getType());
        assertEquals(Map.of(essence, 2, crystal, 1), recipe.getIngredients().values().stream()
                .collect(Collectors.toMap(RecipeIngredient::getBaseItem, RecipeIngredient::getAmount)));
    }

    @Test
    @DisplayName("access is checked against the result's base item once registered")
    void accessIsCheckedAgainstTheResult() {
        final ItemInstance preview = mock(ItemInstance.class);
        when(preview.getBaseItem()).thenReturn(charm);
        when(bench.factory().createPreview(charm)).thenReturn(preview);
        final ItemAccessService access = mock(ItemAccessService.class);
        when(access.isAllowed(any(), any(), any(), any())).thenReturn(false);
        final ImbuementRecipeRegistry registry = new ImbuementRecipeRegistry(mock(RecipeRegistries.class), access);

        registry.registerRecipe(new NamespacedKey("core", "charm"), recipe);

        assertFalse(recipe.canCraft(mock(Player.class)));
        assertTrue(recipe.canCraft(null));
    }

    @Test
    @DisplayName("the registry finds recipes by contents and lists only standard recipes by result")
    void theRegistryFindsRecipes() {
        final RecipeRegistries registries = mock(RecipeRegistries.class);
        final ImbuementRecipeRegistry registry = new ImbuementRecipeRegistry(registries, mock(ItemAccessService.class));
        final NamespacedKey key = new NamespacedKey("core", "charm");
        final ImbuementRecipe socketing = mock(ImbuementRecipe.class);

        registry.registerRecipe(key, recipe);
        registry.registerRecipe(new NamespacedKey("core", "socket"), socketing);

        verify(registries).register(new NamespacedKey("betterpvp", "imbuement"), registry);
        assertEquals(Optional.of(recipe), registry.getRecipe(key));
        assertEquals(Optional.of(recipe), registry.findRecipe(slots(bench.stack(essence, 2), bench.stack(crystal, 1))));
        assertFalse(registry.hasRecipe(slots(bench.stack(essence, 1))));
        assertEquals(List.of(recipe), registry.getRecipesForResult(charm));
        assertEquals(List.of(), registry.getRecipesForResult(mock(SocketableItem.class)));
        assertEquals(Set.of(recipe, socketing), registry.getRecipes());
    }
}
