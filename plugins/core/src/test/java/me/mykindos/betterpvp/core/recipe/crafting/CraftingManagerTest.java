package me.mykindos.betterpvp.core.recipe.crafting;

import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.RecipeBench;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import me.mykindos.betterpvp.core.recipe.minecraft.MinecraftCraftingRecipeAdapter;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The crafting table finds a recipe, asks listeners, then crafts")
class CraftingManagerTest {

    private final RecipeBench bench = new RecipeBench();
    private final RecipeRegistries registries = mock(RecipeRegistries.class);
    private final MinecraftCraftingRecipeAdapter adapter = mock(MinecraftCraftingRecipeAdapter.class);
    private final ItemAccessService access = mock(ItemAccessService.class);
    private final CraftingRecipeRegistry registry = new CraftingRecipeRegistry(registries, adapter, access);
    private final CraftingManager manager = new CraftingManager(registry, bench.factory());
    private final PluginManager pluginManager = mock(PluginManager.class);
    private final Player player = mock(Player.class);
    private final BaseItem gold = mock(BaseItem.class);
    private final BaseItem block = mock(BaseItem.class);
    private final BaseItem nugget = mock(BaseItem.class);
    private final ItemInstance madeBlock = mock(ItemInstance.class);
    private final ShapedCraftingRecipe shaped = new ShapedCraftingRecipe.Builder(block, new String[]{"GG", "GG"},
            bench.factory()).setIngredient('G', new RecipeIngredient(gold, 1)).build();
    private final ShapelessCraftingRecipe shapeless = new ShapelessCraftingRecipe(nugget,
            Map.of(0, new RecipeIngredient(gold, 1), 1, new RecipeIngredient(gold, 1),
                    2, new RecipeIngredient(gold, 1), 3, new RecipeIngredient(gold, 1)), bench.factory(), false);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        when(bench.factory().create(block)).thenReturn(madeBlock);
        when(bench.factory().create(nugget)).thenReturn(mock(ItemInstance.class));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("the registry registers itself as betterpvp:crafting and binds each recipe's access")
    void theRegistryBindsAccess() {
        verify(registries).register(new NamespacedKey("betterpvp", "crafting"), registry);
        registry.registerRecipe(new NamespacedKey("core", "block"), shaped);
        registry.registerRecipe(new NamespacedKey("core", "nugget"), shapeless);
        when(access.isAllowed(any(), any(), any(), any())).thenReturn(false);

        assertFalse(shaped.canCraft(player));
        assertFalse(shapeless.canCraft(player));
        assertTrue(shapeless.canCraft(null));
    }

    @Test
    @DisplayName("a shaped recipe wins over a shapeless one for the same grid")
    void shapedWinsOverShapeless() {
        registry.registerRecipe(new NamespacedKey("core", "nugget"), shapeless);
        registry.registerRecipe(new NamespacedKey("core", "block"), shaped);

        assertSame(shaped, manager.updateCraftingResult(null, square()));
        assertEquals(Optional.of(shapeless), registry.findMatchingRecipe(stacks(square()), RecipeType.SHAPELESS_CRAFTING));
    }

    @Test
    @DisplayName("the shapeless recipe is used when no shaped one fits")
    void shapelessIsTheFallback() {
        registry.registerRecipe(new NamespacedKey("core", "nugget"), shapeless);
        final Map<Integer, ItemInstance> scattered = new HashMap<>(Map.of(0, gold(1), 2, gold(1), 6, gold(1),
                8, gold(1)));

        assertSame(shapeless, manager.updateCraftingResult(null, scattered));
    }

    @Test
    @DisplayName("a listener can cancel the preview or see which recipe matched")
    void aListenerCanCancelThePreview() {
        registry.registerRecipe(new NamespacedKey("core", "block"), shaped);
        final PrepareCraftingRecipeEvent[] seen = new PrepareCraftingRecipeEvent[1];
        listen(PrepareCraftingRecipeEvent.class, event -> seen[0] = event);

        assertSame(shaped, manager.updateCraftingResult(player, square()));
        assertSame(shaped, seen[0].getCraftingRecipe());

        listen(PrepareCraftingRecipeEvent.class, event -> event.setCancelled(true));
        assertNull(manager.updateCraftingResult(player, square()));
    }

    @Test
    @DisplayName("crafting returns the result and the grid with the ingredients used up")
    void craftingUsesUpTheIngredients() {
        registry.registerRecipe(new NamespacedKey("core", "block"), shaped);
        final Map<Integer, ItemInstance> grid = square();

        final CraftingResult result = manager.craftItem(null, grid);

        assertSame(madeBlock, result.result());
        assertTrue(result.newCraftingMatrix().isEmpty());
        assertEquals(Set.of(0, 1, 3, 4), grid.keySet());
    }

    @Test
    @DisplayName("a listener can swap the crafted item, or cancel and keep the grid")
    void aListenerCanSwapOrCancelTheCraft() {
        registry.registerRecipe(new NamespacedKey("core", "block"), shaped);
        final ItemInstance swapped = mock(ItemInstance.class);
        listen(CraftingRecipeEvent.class, event -> event.setResult(swapped));

        assertSame(swapped, manager.craftItem(player, square()).result());

        listen(CraftingRecipeEvent.class, event -> event.setCancelled(true));
        assertNull(manager.craftItem(player, square()));
    }

    @Test
    @DisplayName("nothing is crafted from a grid no recipe fits")
    void nothingIsCraftedFromAnUnknownGrid() {
        registry.registerRecipe(new NamespacedKey("core", "block"), shaped);

        assertNull(manager.craftItem(player, new HashMap<>(Map.of(0, gold(1)))));
        verify(pluginManager, never()).callEvent(any());
    }

    @Test
    @DisplayName("recipes can be cleared, and vanilla defaults come from the adapter")
    void recipesCanBeClearedAndDefaultsAdded() {
        final NamespacedKey key = new NamespacedKey("core", "block");
        registry.registerRecipe(key, shaped);

        registry.clearRecipe(key);
        registry.clearRecipe(key);
        registry.registerMinecraftDefaults();

        assertEquals(Optional.empty(), registry.getRecipe(key));
        assertTrue(registry.getRecipes().isEmpty());
        verify(adapter).registerDefaults(any());
        assertSame(registry, manager.getRegistry());
    }

    @Test
    @DisplayName("a vanilla recipe from the defaults can be crafted by a player")
    void vanillaDefaultsCanBeCrafted() {
        final NamespacedKey key = NamespacedKey.minecraft("gold_block");
        doAnswer(invocation -> {
            final Map<NamespacedKey, CraftingRecipe> defaults = invocation.getArgument(0);
            defaults.put(key, shaped);
            return null;
        }).when(adapter).registerDefaults(any());
        when(access.isAllowed(any(), any(), any(), any())).thenReturn(true);

        registry.registerMinecraftDefaults();

        assertEquals(Optional.of(shaped), registry.getRecipe(key));
        assertTrue(shaped.canCraft(player));
        verify(access).isAllowed(any(), any(), any(), any());
    }

    private Map<Integer, ItemInstance> square() {
        return new HashMap<>(Map.of(0, gold(1), 1, gold(1), 3, gold(1), 4, gold(1)));
    }

    private ItemInstance gold(int amount) {
        return bench.instance(bench.stack(gold, amount));
    }

    private static Map<Integer, ItemStack> stacks(Map<Integer, ItemInstance> grid) {
        final Map<Integer, ItemStack> stacks = new HashMap<>();
        grid.forEach((slot, instance) -> stacks.put(slot, instance.createItemStack()));
        return stacks;
    }

    private <T extends Event> void listen(Class<T> type, Consumer<T> reaction) {
        doAnswer(invocation -> {
            final Object event = invocation.getArgument(0);
            if (type.isInstance(event)) {
                reaction.accept(type.cast(event));
            }
            return null;
        }).when(pluginManager).callEvent(any());
    }
}
