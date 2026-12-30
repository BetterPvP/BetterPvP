package me.mykindos.betterpvp.core.recipe.minecraft;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.ShapelessCraftingRecipe;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.io.ByteArrayInputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Vanilla crafting recipes are turned into our own, and can be switched off")
class MinecraftCraftingRecipeAdapterTest {

    private static final NamespacedKey PICKAXE = new NamespacedKey("test", "pickaxe");
    private static final NamespacedKey MIX = new NamespacedKey("test", "mix");

    private final Map<Material, BaseItem> items = new EnumMap<>(Material.class);
    private final ItemFactory factory = mock(ItemFactory.class);
    private final CraftingRecipeRegistry registry = mock(CraftingRecipeRegistry.class);
    private MinecraftCraftingRecipeAdapter adapter;

    @BeforeEach
    void setUp() {
        MockBukkit.mock(new ServerMock() {
            /** The mock's own version stops after the first recipe it removes. */
            @Override
            public boolean removeRecipes(Iterable<NamespacedKey> keys) {
                keys.forEach(key -> super.removeRecipes(List.of(key)));
                return true;
            }
        });
        when(factory.getFallbackItem(any(ItemStack.class)))
                .thenAnswer(invocation -> item(((ItemStack) invocation.getArgument(0)).getType()));
        when(factory.fromItemStack(any(ItemStack.class))).thenAnswer(invocation -> {
            final Material type = ((ItemStack) invocation.getArgument(0)).getType();
            if (type == Material.BEDROCK) {
                return Optional.empty();
            }
            final ItemInstance instance = mock(ItemInstance.class);
            when(instance.getBaseItem()).thenReturn(item(type));
            return Optional.of(instance);
        });
        adapter = new MinecraftCraftingRecipeAdapter(() -> factory, () -> registry);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a shaped recipe keeps its shape, its ingredients and how many it makes")
    void shapedRecipesKeepTheirShape() {
        final ShapedRecipe pickaxe = new ShapedRecipe(PICKAXE, new ItemStack(Material.IRON_PICKAXE, 2));
        pickaxe.shape("III", " S ", " S ");
        pickaxe.setIngredient('I', Material.IRON_INGOT);
        pickaxe.setIngredient('S', new RecipeChoice.MaterialChoice(Material.STICK, Material.BAMBOO));

        final ShapedCraftingRecipe converted = assertInstanceOf(ShapedCraftingRecipe.class,
                adapter.convertToCustomRecipe(pickaxe));

        assertSame(item(Material.IRON_PICKAXE), converted.getResult());
        assertEquals(3, converted.getWidth());
        assertEquals(3, converted.getHeight());
        assertEquals(5, converted.getIngredients().size());
        assertEquals(Set.of(item(Material.STICK), item(Material.BAMBOO)), ingredientsWith(converted.getIngredients(),
                item(Material.STICK)));
        assertEquals(2, amountMade(converted.getResultCustomizer()));
    }

    @Test
    @DisplayName("a shapeless recipe keeps each ingredient, exact items included, and drops ones it can't read")
    void shapelessRecipesKeepTheirIngredients() {
        final ShapelessRecipe mix = new ShapelessRecipe(MIX, new ItemStack(Material.MUSHROOM_STEW));
        mix.addIngredient(Material.BOWL);
        mix.addIngredient(new RecipeChoice.ExactChoice(new ItemStack(Material.RED_MUSHROOM)));
        mix.addIngredient(Material.BEDROCK);

        final ShapelessCraftingRecipe converted = assertInstanceOf(ShapelessCraftingRecipe.class,
                adapter.convertToCustomRecipe(mix));

        assertEquals(2, converted.getIngredients().size());
        assertEquals(Set.of(item(Material.BOWL), item(Material.RED_MUSHROOM)), converted.getIngredients().values()
                .stream().flatMap(ingredient -> ingredient.getBaseItems().stream()).collect(Collectors.toSet()));
        assertTrue(converted.getIngredients().values().stream().allMatch(ingredient -> ingredient.getAmount() == 1));
        assertEquals(1, amountMade(converted.getResultCustomizer()));
    }

    @Test
    @DisplayName("smelting and other non-crafting recipes aren't converted")
    void otherRecipesAreNotConverted() {
        assertNull(adapter.convertToCustomRecipe(new FurnaceRecipe(new NamespacedKey("test", "glass"),
                new ItemStack(Material.GLASS), Material.SAND, 0.1f, 200)));
    }

    @Test
    @DisplayName("the server's crafting recipes are all collected, except ones switched off by material")
    void serverRecipesAreCollectedUntilSwitchedOff() {
        addPickaxe();
        final ShapelessRecipe mix = new ShapelessRecipe(MIX, new ItemStack(Material.MUSHROOM_STEW));
        mix.addIngredient(Material.BOWL);
        Bukkit.addRecipe(mix);
        Bukkit.addRecipe(new FurnaceRecipe(new NamespacedKey("test", "glass"), new ItemStack(Material.GLASS),
                Material.SAND, 0.1f, 200));

        final Map<NamespacedKey, CraftingRecipe> defaults = new HashMap<>();
        adapter.registerDefaults(defaults);
        assertTrue(defaults.keySet().containsAll(Set.of(PICKAXE, MIX)));
        assertFalse(defaults.containsKey(new NamespacedKey("test", "glass")));

        adapter.disableRecipesFor(Set.of(Material.IRON_PICKAXE));

        verify(registry).clearRecipe(PICKAXE);
        assertNull(Bukkit.getRecipe(PICKAXE));
        assertFalse(adapter.getRecipes().containsKey(PICKAXE));
        assertTrue(adapter.getRecipes().containsKey(MIX));
    }

    @Test
    @DisplayName("the recipes config switches recipes off by material and by key, skipping names it can't read")
    void configSwitchesRecipesOff() {
        addPickaxe();
        final ShapelessRecipe mix = new ShapelessRecipe(MIX, new ItemStack(Material.MUSHROOM_STEW));
        mix.addIngredient(Material.BOWL);
        Bukkit.addRecipe(mix);
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("disabled.materials", List.of("iron_pickaxe", "not_a_material"));
        config.set("disabled.keys", List.of("test:mix", "Not A Key!"));
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        when(plugin.getName()).thenReturn("Test");
        when(plugin.getResource("configs/items/recipes.yml")).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(plugin.getConfig("items/recipes")).thenReturn(config);

        adapter.disableRecipesFromConfig(plugin);

        verify(registry).clearRecipe(PICKAXE);
        verify(registry).clearRecipe(MIX);
        verify(plugin).saveConfig();
        assertNull(Bukkit.getRecipe(PICKAXE));
        assertNull(Bukkit.getRecipe(MIX));
    }

    @Test
    @DisplayName("a plugin without a recipes config switches nothing off")
    void noConfigSwitchesNothingOff() {
        final BPvPPlugin plugin = mock(BPvPPlugin.class);

        adapter.disableRecipesFromConfig(plugin);

        verify(plugin, never()).getConfig("items/recipes");
        verify(registry, never()).clearRecipe(any());
    }

    private void addPickaxe() {
        final ShapedRecipe pickaxe = new ShapedRecipe(PICKAXE, new ItemStack(Material.IRON_PICKAXE));
        pickaxe.shape("III", " S ", " S ");
        pickaxe.setIngredient('I', Material.IRON_INGOT);
        pickaxe.setIngredient('S', Material.STICK);
        Bukkit.addRecipe(pickaxe);
    }

    private static Set<BaseItem> ingredientsWith(Map<Integer, RecipeIngredient> ingredients, BaseItem item) {
        return ingredients.values().stream().filter(ingredient -> ingredient.getBaseItems().contains(item))
                .findFirst().orElseThrow().getBaseItems();
    }

    private static int amountMade(Consumer<ItemInstance> customizer) {
        final ItemStack made = new ItemStack(Material.STONE);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getItemStack()).thenReturn(made);
        customizer.accept(instance);
        return made.getAmount();
    }

    private BaseItem item(Material material) {
        return items.computeIfAbsent(material, type -> mock(BaseItem.class));
    }
}
