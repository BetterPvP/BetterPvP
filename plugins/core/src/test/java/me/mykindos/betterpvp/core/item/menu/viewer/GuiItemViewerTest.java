package me.mykindos.betterpvp.core.item.menu.viewer;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.gui.Gui;
import me.mykindos.betterpvp.core.inventory.window.AbstractSingleWindow;
import me.mykindos.betterpvp.core.inventory.window.WindowManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemNames;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.StubItems;
import me.mykindos.betterpvp.core.item.pagination.LoreRotationClock;
import me.mykindos.betterpvp.core.recipe.Recipe;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipe;
import me.mykindos.betterpvp.core.recipe.menu.GuiRecipeViewer;
import me.mykindos.betterpvp.core.recipe.resolver.LookupParameter;
import me.mykindos.betterpvp.core.recipe.resolver.RecipeResolver;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The item viewer lists and filters every item, and opens the recipes that make or use one")
class GuiItemViewerTest {

    private static final int[] FIRST_SLOTS = {1, 2, 3, 5};
    private static final int NAME_SEARCH = 45;
    private static final int RARITY = 47;
    // Where the crafting recipe viewer's first grid slot lands inside the recipe viewer
    private static final int FIRST_INGREDIENT = 14;

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private StubItems items;
    private final List<Recipe<?>> recipes = new ArrayList<>();
    private RecipeBrowsing browsing;
    private GuiItemViewer viewer;

    @BeforeEach
    void setUp() {
        GuiItemViewer.invalidateCache();
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);

        items = new StubItems()
                .add(Material.IRON_SWORD, ItemRarity.RARE)
                .add(Material.OAK_LOG, ItemRarity.COMMON)
                .add(Material.STICK, ItemRarity.COMMON)
                .add(Material.CRAFTING_TABLE, ItemRarity.COMMON);
        final Map<NamespacedKey, BaseItem> pool = new LinkedHashMap<>();
        pool.put(new NamespacedKey("minecraft", "stick"), items.base(Material.STICK));
        pool.put(new NamespacedKey("betterpvp", "oak_beam"), items.base(Material.OAK_LOG));
        pool.put(new NamespacedKey("betterpvp", "iron_blade"), items.base(Material.IRON_SWORD));
        final ItemRegistry registry = mock(ItemRegistry.class);
        when(registry.getItemsSorted()).thenReturn(pool);
        when(registry.getItem("core:workbench")).thenReturn(items.base(Material.CRAFTING_TABLE));
        when(items.factory().getItemRegistry()).thenReturn(registry);

        // Two logs make an iron blade, and only with a blueprint
        recipes.add(blade(2, true));

        final RecipeResolver<Recipe<?>> resolver = mock();
        when(resolver.lookup(any(LookupParameter[].class))).thenAnswer(invocation -> {
            final Object[] parameters = invocation.getArguments();
            return CompletableFuture.completedFuture(recipes.stream()
                    .filter(recipe -> Arrays.stream(parameters)
                            .allMatch(parameter -> ((LookupParameter) parameter).test(recipe)))
                    .collect(LinkedList::new, LinkedList::add, LinkedList::addAll));
        });
        final RecipeRegistries registries = mock(RecipeRegistries.class);
        when(registries.getResolver()).thenReturn(resolver);
        browsing = new RecipeBrowsing(core, items.factory(), registries, mock(LoreRotationClock.class));

        viewer = new GuiItemViewer(browsing);
        viewer.show(player);
        settle();
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
        GuiItemViewer.invalidateCache();
    }

    @Test
    @DisplayName("only custom items show at first, by name, and the star shows Minecraft's too")
    void customItemsShowFirstAndTheStarAddsMinecraftItems() {
        assertListed(Material.IRON_SWORD, Material.OAK_LOG);

        MenuWindows.click(player, 46, ClickType.LEFT);
        settle();

        assertListed(Material.IRON_SWORD, Material.OAK_LOG, Material.STICK);
    }

    @Test
    @DisplayName("the rarity button steps through the rarities forwards on a left click and back on a right click")
    void theRarityButtonFiltersByRarity() {
        MenuWindows.click(player, RARITY, ClickType.LEFT);
        settle();
        assertListed(Material.OAK_LOG);

        MenuWindows.click(player, RARITY, ClickType.LEFT);
        MenuWindows.click(player, RARITY, ClickType.LEFT);
        settle();
        assertListed(Material.IRON_SWORD);

        MenuWindows.click(player, RARITY, ClickType.RIGHT);
        settle();
        assertListed();

        MenuWindows.click(player, RARITY, ClickType.RIGHT);
        MenuWindows.click(player, RARITY, ClickType.RIGHT);
        settle();
        assertListed(Material.IRON_SWORD, Material.OAK_LOG);

        MenuWindows.click(player, RARITY, ClickType.RIGHT);
        settle();
        assertListed();
        assertEquals("core.menu.button.rarity.all", ItemNames.in(viewer, RARITY));
    }

    @Test
    @DisplayName("a name search matches part of an item's key, or its letters in any order once three are typed")
    void aNameSearchMatchesPartsOrLetters() {
        search("blade");
        assertListed(Material.IRON_SWORD);

        search("blade_iron");
        assertListed(Material.IRON_SWORD);

        search("ak");
        assertListed(Material.OAK_LOG);

        search("zzz");
        assertListed();

        MenuWindows.click(player, NAME_SEARCH, ClickType.RIGHT);
        settle();
        assertListed(Material.IRON_SWORD, Material.OAK_LOG);
    }

    @Test
    @DisplayName("left clicking an item opens the recipes that make it, and the back button returns to the list")
    void leftClickingOpensTheRecipesThatMakeAnItem() {
        MenuWindows.click(player, FIRST_SLOTS[0], ClickType.LEFT);

        final GuiRecipeViewer recipeViewer = assertInstanceOf(GuiRecipeViewer.class, openGui());
        final Inventory shown = MenuWindows.shown(player);
        assertEquals(Material.OAK_LOG, shown.getItem(FIRST_INGREDIENT).getType());
        assertEquals(2, shown.getItem(FIRST_INGREDIENT).getAmount());
        assertEquals(Material.IRON_SWORD, shown.getItem(20).getType());
        assertEquals("core.menu.recipe.crafting.blueprint.required.name", ItemNames.in(recipeViewer, 21));

        MenuWindows.click(player, 45, ClickType.LEFT);

        assertSame(viewer, openGui());
    }

    @Test
    @DisplayName("right clicking an item opens the recipes that use it, and an item with none stays put")
    void rightClickingOpensTheRecipesThatUseAnItem() {
        MenuWindows.click(player, FIRST_SLOTS[0], ClickType.RIGHT);
        MenuWindows.click(player, FIRST_SLOTS[1], ClickType.LEFT);
        MenuWindows.click(player, FIRST_SLOTS[1], ClickType.MIDDLE);
        assertSame(viewer, openGui());

        MenuWindows.click(player, FIRST_SLOTS[1], ClickType.RIGHT);

        final GuiRecipeViewer recipeViewer = assertInstanceOf(GuiRecipeViewer.class, openGui());
        assertEquals(Material.IRON_SWORD, MenuWindows.shown(player).getItem(20).getType());
        assertEquals(1, recipeViewer.getPageAmount());
    }

    @Test
    @DisplayName("several recipes each get a page, and a recipe that needs no blueprint says so")
    void severalRecipesEachGetAPage() {
        recipes.add(blade(3, false));
        GuiItemViewer.invalidateCache();
        viewer.refresh();
        settle();

        MenuWindows.click(player, FIRST_SLOTS[0], ClickType.LEFT);
        final GuiRecipeViewer recipeViewer = assertInstanceOf(GuiRecipeViewer.class, openGui());
        assertEquals(2, recipeViewer.getPageAmount());

        MenuWindows.click(player, 26, ClickType.LEFT);

        assertEquals(1, recipeViewer.getCurrentPage());
        assertEquals(3, MenuWindows.shown(player).getItem(FIRST_INGREDIENT).getAmount());
        assertEquals("core.menu.recipe.crafting.blueprint.none.name", ItemNames.in(recipeViewer, 21));
    }

    @Test
    @DisplayName("the recipe viewer refuses a kind of recipe it can't draw")
    void theRecipeViewerRefusesUnknownRecipes() {
        final List<Recipe<?>> unknown = List.of(mock(Recipe.class));

        assertThrows(IllegalArgumentException.class, () -> new GuiRecipeViewer(browsing, unknown, viewer));
    }

    private CraftingRecipe blade(int logs, boolean needsBlueprint) {
        final CraftingRecipe recipe = mock(CraftingRecipe.class);
        when(recipe.getIngredients()).thenReturn(Map.of(0, new RecipeIngredient(items.base(Material.OAK_LOG), logs)));
        when(recipe.previewResult()).thenAnswer(invocation -> items.factory().createPreview(items.base(Material.IRON_SWORD)));
        when(recipe.needsBlueprint()).thenReturn(needsBlueprint);
        return recipe;
    }

    private void assertListed(Material... expected) {
        final Inventory shown = MenuWindows.shown(player);
        for (int i = 0; i < FIRST_SLOTS.length; i++) {
            if (i < expected.length) {
                assertEquals(expected[i], shown.getItem(FIRST_SLOTS[i]).getType());
            } else {
                assertNull(shown.getItem(FIRST_SLOTS[i]));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void search(String query) {
        try {
            final Field setter = viewer.getItem(NAME_SEARCH).getClass().getDeclaredField("setter");
            setter.setAccessible(true);
            ((Consumer<String>) setter.get(viewer.getItem(NAME_SEARCH))).accept(query);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
        settle();
    }

    private Gui openGui() {
        return ((AbstractSingleWindow) WindowManager.getInstance().getOpenWindow(player)).getGui();
    }

    /** Waits for the search running off the main thread, then runs what it handed back to the main thread. */
    private void settle() {
        try {
            final Field field = GuiItemViewer.class.getDeclaredField("searchFuture");
            field.setAccessible(true);
            final long deadline = System.currentTimeMillis() + 5_000;
            while (!((CompletableFuture<?>) field.get(viewer)).isDone() && System.currentTimeMillis() < deadline) {
                Thread.onSpinWait();
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
        server.getScheduler().performTicks(2);
    }
}
