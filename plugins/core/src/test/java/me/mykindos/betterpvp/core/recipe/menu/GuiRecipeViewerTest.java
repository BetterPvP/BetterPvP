package me.mykindos.betterpvp.core.recipe.menu;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.anvil.AnvilRecipe;
import me.mykindos.betterpvp.core.anvil.AnvilRecipeResult;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipe;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeResult;
import me.mykindos.betterpvp.core.inventory.gui.Gui;
import me.mykindos.betterpvp.core.inventory.window.AbstractSingleWindow;
import me.mykindos.betterpvp.core.inventory.window.WindowManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemNames;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.StubItems;
import me.mykindos.betterpvp.core.item.component.impl.fuel.FuelComponent;
import me.mykindos.betterpvp.core.item.menu.viewer.AlloyButton;
import me.mykindos.betterpvp.core.item.menu.viewer.RecipeBrowsing;
import me.mykindos.betterpvp.core.item.pagination.LoreRotationClock;
import me.mykindos.betterpvp.core.metal.casting.CastingMold;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipe;
import me.mykindos.betterpvp.core.recipe.Recipe;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipe;
import me.mykindos.betterpvp.core.recipe.resolver.LookupParameter;
import me.mykindos.betterpvp.core.recipe.resolver.RecipeResolver;
import me.mykindos.betterpvp.core.recipe.smelting.Alloy;
import me.mykindos.betterpvp.core.recipe.smelting.LiquidAlloy;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipe;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingResult;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The recipe viewer gives each kind of recipe a page, and alloys lead on to how they're made and used")
class GuiRecipeViewerTest {

    // Where a recipe page's slots land inside the recipe viewer, which draws each page one column in
    private static final int FIRST_INGREDIENT = 14;
    private static final int RESULT = 20;
    private static final int CAST_ALLOY = 24;
    private static final int BOTTOM = 42;
    private static final int NEXT = 26;

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private StubItems items;
    private RecipeResolver<Recipe<?>> resolver;
    private final List<Recipe<?>> recipes = new ArrayList<>();
    private RecipeBrowsing browsing;
    private Alloy steel;
    private CraftingRecipe crafting;
    private CastingMoldRecipe casting;
    private SmeltingRecipe smelting;
    private AnvilRecipe hammering;
    private ImbuementRecipe imbuing;

    @BeforeEach
    void setUp() {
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
                .add(Material.RAW_IRON, ItemRarity.COMMON)
                .add(Material.COAL, ItemRarity.COMMON)
                .add(Material.CHARCOAL, ItemRarity.COMMON)
                .add(Material.MACE, ItemRarity.COMMON)
                .add(Material.CRAFTING_TABLE, ItemRarity.COMMON)
                .add(Material.CLAY_BALL, ItemRarity.COMMON, mock(CastingMold.class));
        // Coal burns hot enough to smelt steel and charcoal doesn't
        when(items.base(Material.COAL).getComponent(FuelComponent.class))
                .thenReturn(Optional.of(new FuelComponent(100, 1_000)));
        when(items.base(Material.CHARCOAL).getComponent(FuelComponent.class))
                .thenReturn(Optional.of(new FuelComponent(100, 500)));
        final Map<NamespacedKey, BaseItem> all = new LinkedHashMap<>();
        all.put(new NamespacedKey("core", "coal"), items.base(Material.COAL));
        all.put(new NamespacedKey("core", "charcoal"), items.base(Material.CHARCOAL));
        all.put(new NamespacedKey("core", "log"), items.base(Material.OAK_LOG));
        final ItemRegistry registry = mock(ItemRegistry.class);
        when(registry.getItems()).thenReturn(all);
        when(registry.getItem(anyString())).thenReturn(items.base(Material.CRAFTING_TABLE));
        when(registry.getItem("core:hammer")).thenReturn(items.base(Material.MACE));
        when(items.factory().getItemRegistry()).thenReturn(registry);

        steel = mock(Alloy.class);
        when(steel.getName()).thenReturn("Steel");
        when(steel.getTextureKey()).thenReturn("steel");
        when(steel.getColor()).thenReturn(Color.GRAY);
        buildRecipes();

        resolver = mock();
        when(resolver.lookup(any(LookupParameter[].class))).thenAnswer(invocation -> {
            final Object[] parameters = invocation.getArguments();
            return CompletableFuture.completedFuture(recipes.stream()
                    .filter(recipe -> Arrays.stream(parameters)
                            .allMatch(parameter -> ((LookupParameter) parameter).test(recipe)))
                    .collect(LinkedList::new, LinkedList::add, LinkedList::addAll));
        });
        final RecipeRegistries registries = mock(RecipeRegistries.class);
        when(registries.getResolver()).thenReturn(resolver);
        browsing = mock(RecipeBrowsing.class);
        when(browsing.getPlugin()).thenReturn(core);
        when(browsing.getItemFactory()).thenReturn(items.factory());
        when(browsing.getRecipeRegistries()).thenReturn(registries);
        when(browsing.getRotationClock()).thenReturn(mock(LoreRotationClock.class));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("pages run crafting, casting, smelting, hammering then imbuing, whatever order the recipes came in")
    void pagesAreOrderedByKindOfRecipe() {
        final GuiRecipeViewer viewer = open(List.of(imbuing, hammering, smelting, casting, crafting));
        assertEquals(5, viewer.getPageAmount());

        // Crafting: two logs make a sword
        assertEquals(Material.OAK_LOG, shown().getItem(FIRST_INGREDIENT).getType());
        assertEquals(2, shown().getItem(FIRST_INGREDIENT).getAmount());
        assertEquals(Material.IRON_SWORD, shown().getItem(RESULT).getType());

        // Casting: the mold, the alloy it needs and the item it casts
        MenuWindows.click(player, NEXT, ClickType.LEFT);
        assertEquals(Material.CLAY_BALL, shown().getItem(15).getType());
        assertEquals("Steel", ItemNames.in(viewer, CAST_ALLOY));
        assertEquals(Material.IRON_SWORD, shown().getItem(33).getType());
        assertEquals(Material.IRON_SWORD, shown().getItem(RESULT).getType());

        // Smelting: the ores, the alloy it yields and only the fuel hot enough for it
        MenuWindows.click(player, NEXT, ClickType.LEFT);
        assertEquals(Set.of(Material.RAW_IRON, Material.OAK_LOG),
                Set.of(shown().getItem(FIRST_INGREDIENT).getType(), shown().getItem(15).getType()));
        assertEquals("Steel", ItemNames.in(viewer, RESULT));
        assertEquals(Material.PAPER, shown().getItem(33).getType());
        assertEquals(Material.COAL, shown().getItem(BOTTOM).getType());

        // Hammering: the ingot, the hammer showing its swings, and the result
        MenuWindows.click(player, NEXT, ClickType.LEFT);
        assertEquals(Material.RAW_IRON, shown().getItem(FIRST_INGREDIENT).getType());
        assertEquals(Material.MACE, shown().getItem(BOTTOM).getType());
        assertEquals(6, shown().getItem(BOTTOM).getAmount());
        assertEquals("4 core.menu.recipe.hammering.swings.label", ItemNames.in(viewer, BOTTOM));
        assertEquals(Material.IRON_SWORD, shown().getItem(RESULT).getType());

        // Imbuing: the item and what it becomes
        MenuWindows.click(player, NEXT, ClickType.LEFT);
        assertEquals(4, viewer.getCurrentPage());
        assertEquals(Material.IRON_SWORD, shown().getItem(FIRST_INGREDIENT).getType());
        assertEquals(Material.IRON_SWORD, shown().getItem(RESULT).getType());
    }

    @Test
    @DisplayName("a cast's alloy opens how it's smelted on a left click and what casts it on a right click")
    void aCastsAlloyLeadsOnToItsRecipes() {
        final GuiRecipeViewer casts = open(List.of(casting));

        MenuWindows.click(player, CAST_ALLOY, ClickType.LEFT);
        final GuiRecipeViewer smelts = assertInstanceOf(GuiRecipeViewer.class, openGui());
        assertNotSame(casts, smelts);
        assertEquals(Material.COAL, shown().getItem(BOTTOM).getType());

        MenuWindows.click(player, 45, ClickType.LEFT);
        assertSame(casts, openGui());

        MenuWindows.click(player, CAST_ALLOY, ClickType.RIGHT);
        assertEquals(Material.CLAY_BALL, shown().getItem(15).getType());
        assertNotSame(casts, openGui());
    }

    @Test
    @DisplayName("the alloy a smelt yields is only shown, and a middle click or an alloy with nothing to show stays put")
    void aShownAlloyStaysPut() {
        final GuiRecipeViewer smelts = open(List.of(smelting));
        MenuWindows.click(player, RESULT, ClickType.LEFT);
        assertSame(smelts, openGui());

        final GuiRecipeViewer casts = open(List.of(casting));
        MenuWindows.click(player, CAST_ALLOY, ClickType.MIDDLE);
        assertSame(casts, openGui());

        recipes.remove(smelting);
        final GuiRecipeViewer unsmeltable = open(List.of(casting));
        MenuWindows.click(player, CAST_ALLOY, ClickType.LEFT);
        assertSame(unsmeltable, openGui());
    }

    @Test
    @DisplayName("an alloy button names the buckets and offers what it can show, or says it couldn't load")
    void anAlloyButtonDescribesItself() {
        final AlloyButton loaded = new AlloyButton(browsing, steel, 2_000, false, Component.text("Needs"));
        server.getScheduler().performTicks(1);
        final List<String> offers = lore(loaded);
        assertEquals("Needs: 2 buckets", offers.getFirst());
        assertTrue(offers.stream().anyMatch(line -> line.endsWith("core.menu.alloy.view-recipes.action")));
        assertTrue(offers.stream().anyMatch(line -> line.endsWith("core.menu.alloy.view-usages.action")));

        assertEquals(List.of("Needs: 1 bucket"),
                lore(new AlloyButton(browsing, steel, 1_000, true, Component.text("Needs"))));

        when(resolver.lookup(any(LookupParameter[].class))).thenReturn(CompletableFuture.failedFuture(new IllegalStateException()));
        final AlloyButton failed = new AlloyButton(browsing, steel, 1_000, false, Component.text("Needs"));
        assertEquals(List.of("Needs: 1 bucket", "core.menu.alloy.error.lore"), lore(failed));
    }

    private void buildRecipes() {
        crafting = mock(CraftingRecipe.class);
        when(crafting.getIngredients()).thenReturn(Map.of(0, new RecipeIngredient(items.base(Material.OAK_LOG), 2)));
        when(crafting.previewResult()).thenAnswer(invocation -> preview(Material.IRON_SWORD));

        casting = mock(CastingMoldRecipe.class);
        when(casting.getBaseMold()).thenReturn((CastingMold) items.base(Material.CLAY_BALL));
        when(casting.getAlloy()).thenReturn(steel);
        when(casting.getRequiredMillibuckets()).thenReturn(1_000);
        when(casting.getResult()).thenReturn(items.base(Material.IRON_SWORD));
        when(casting.previewResult()).thenAnswer(invocation -> preview(Material.IRON_SWORD));

        final Map<BaseItem, Integer> ores = new LinkedHashMap<>();
        ores.put(items.base(Material.RAW_IRON), 3);
        ores.put(items.base(Material.OAK_LOG), 1);
        smelting = new SmeltingRecipe(ores, new SmeltingResult(new LiquidAlloy(steel, 1_000)), 800, items.factory());

        hammering = mock(AnvilRecipe.class);
        when(hammering.getIngredients()).thenReturn(Map.of(0, new RecipeIngredient(items.base(Material.RAW_IRON), 1)));
        when(hammering.getHammerSwings()).thenReturn(4);
        when(hammering.getRequiredHammerSwings()).thenReturn(6);
        when(hammering.previewResult()).thenAnswer(invocation -> new AnvilRecipeResult(preview(Material.IRON_SWORD)));

        imbuing = mock(ImbuementRecipe.class);
        when(imbuing.getIngredients()).thenReturn(Map.of(0, new RecipeIngredient(items.base(Material.IRON_SWORD), 1)));
        when(imbuing.previewResult()).thenAnswer(invocation -> new ImbuementRecipeResult(preview(Material.IRON_SWORD)));

        recipes.addAll(List.of(crafting, casting, smelting, hammering, imbuing));
    }

    private GuiRecipeViewer open(List<Recipe<?>> shown) {
        final GuiRecipeViewer viewer = new GuiRecipeViewer(browsing, shown, null);
        viewer.show(player);
        // The item and alloy buttons look their recipes up and draw once the main thread gets the answer
        server.getScheduler().performTicks(1);
        return viewer;
    }

    private ItemInstance preview(Material material) {
        return items.factory().createPreview(items.base(material));
    }

    private Inventory shown() {
        return MenuWindows.shown(player);
    }

    private Gui openGui() {
        return ((AbstractSingleWindow) WindowManager.getInstance().getOpenWindow(player)).getGui();
    }

    private static List<String> lore(AlloyButton button) {
        return button.getItemProvider(null).get().lore().stream().map(ItemNames::of).collect(Collectors.toList());
    }
}
