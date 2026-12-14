package me.mykindos.betterpvp.core.block.impl.workbench;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.inventory.event.PlayerUpdateReason;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemNames;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.StubItems;
import me.mykindos.betterpvp.core.item.component.impl.blueprint.BlueprintComponent;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingManager;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.resolver.LookupParameter;
import me.mykindos.betterpvp.core.recipe.resolver.RecipeResolver;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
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
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The workbench crafts on its grid, fills it from quick crafts and unlocks recipes with a blueprint")
class GuiWorkbenchTest {

    private static final int BLUEPRINT = 22;
    private static final int RESULT = 24;
    private static final int FIRST_QUICK_CRAFT = 47;
    private static final int FIRST_LISTED_CRAFT = 10;

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private StubItems items;
    private CraftingRecipe recipe;
    private final List<CraftingRecipe> quickCrafts = new ArrayList<>();
    private GuiWorkbench workbench;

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
                .add(Material.OAK_LOG, ItemRarity.COMMON)
                .add(Material.OAK_PLANKS, ItemRarity.COMMON)
                .add(Material.STICK, ItemRarity.COMMON);

        // Two logs in the first grid slot make four planks
        recipe = mock(CraftingRecipe.class);
        when(recipe.canCraft(any())).thenReturn(true);
        when(recipe.getIngredients()).thenReturn(Map.of(0, new RecipeIngredient(items.base(Material.OAK_LOG), 2)));
        when(recipe.previewResult()).thenAnswer(invocation -> instance(planks()));
        when(recipe.createResult()).thenAnswer(invocation -> instance(planks()));
        items.add(Material.PAPER, ItemRarity.RARE, new BlueprintComponent(new ArrayList<>(List.of(recipe))));
        quickCrafts.add(recipe);

        workbench = new GuiWorkbench(core, player, crafting(), items.factory(), mock(ClientManager.class));
        workbench.show(player);
        server.getScheduler().performTicks(1);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the crafting tab lists the quick crafts the player can make and blanks the rest")
    void theCraftingTabListsQuickCrafts() {
        assertEquals(0, workbench.getCurrentTab());
        assertEquals(Material.OAK_PLANKS, MenuWindows.shown(player).getItem(FIRST_QUICK_CRAFT).getType());
        assertEquals("core.menu.workbench.no-quick-craft.name",
                ItemNames.in(workbench.craftingGui, FIRST_QUICK_CRAFT + 1));
        assertEquals("Add Blueprint", ItemNames.in(workbench.craftingGui, BLUEPRINT));
    }

    @Test
    @DisplayName("a quick craft moves one craft's ingredients from the inventory to the grid and shows the result")
    void aQuickCraftFillsTheGrid() {
        player.getInventory().addItem(new ItemStack(Material.OAK_LOG, 5));

        MenuWindows.click(player, FIRST_QUICK_CRAFT, ClickType.LEFT);
        server.getScheduler().performTicks(2);

        assertEquals(2, workbench.craftingGui.getCraftingMatrix().getItem(0).getAmount());
        assertTrue(player.getInventory().contains(Material.OAK_LOG, 3));
        assertFalse(player.getInventory().contains(Material.OAK_LOG, 4));
        assertEquals(Material.OAK_PLANKS, MenuWindows.shown(player).getItem(RESULT).getType());
    }

    @Test
    @DisplayName("a shift quick craft moves every whole craft's ingredients to the grid")
    void aShiftQuickCraftFillsTheGridForEveryCraft() {
        player.getInventory().addItem(new ItemStack(Material.OAK_LOG, 7));

        MenuWindows.click(player, FIRST_QUICK_CRAFT, ClickType.SHIFT_LEFT);

        assertEquals(6, workbench.craftingGui.getCraftingMatrix().getItem(0).getAmount());
        assertTrue(player.getInventory().contains(Material.OAK_LOG, 1));
        assertFalse(player.getInventory().contains(Material.OAK_LOG, 2));
    }

    @Test
    @DisplayName("a quick craft first hands back what was on the grid, and can use it for the craft")
    void aQuickCraftClearsTheGridFirst() {
        putOnGrid(4, Material.OAK_LOG, 3);
        putOnGrid(8, Material.STICK, 1);

        MenuWindows.click(player, FIRST_QUICK_CRAFT, ClickType.LEFT);

        assertEquals(2, workbench.craftingGui.getCraftingMatrix().getItem(0).getAmount());
        assertNull(workbench.craftingGui.getCraftingMatrix().getItem(4));
        assertNull(workbench.craftingGui.getCraftingMatrix().getItem(8));
        assertTrue(player.getInventory().contains(Material.OAK_LOG, 1));
        assertTrue(player.getInventory().contains(Material.STICK, 1));
    }

    @Test
    @DisplayName("a quick craft without enough ingredients, a blank button or an odd click leaves the grid empty")
    void aQuickCraftWithoutIngredientsDoesNothing() {
        player.getInventory().addItem(new ItemStack(Material.OAK_LOG, 1));

        MenuWindows.click(player, FIRST_QUICK_CRAFT, ClickType.LEFT);
        MenuWindows.click(player, FIRST_QUICK_CRAFT, ClickType.SHIFT_LEFT);
        MenuWindows.click(player, FIRST_QUICK_CRAFT + 1, ClickType.LEFT);
        player.getInventory().addItem(new ItemStack(Material.OAK_LOG, 1));
        MenuWindows.click(player, FIRST_QUICK_CRAFT, ClickType.MIDDLE);

        assertNull(workbench.craftingGui.getCraftingMatrix().getItem(0));
        assertTrue(player.getInventory().contains(Material.OAK_LOG, 2));
    }

    @Test
    @DisplayName("the quick craft tab lists every quick craft, crafts from it and goes back to the grid")
    void theQuickCraftTabCraftsAndGoesBack() {
        quickCrafts.add(recipe);
        workbench.updateQuickCrafts();
        server.getScheduler().performTicks(1);

        MenuWindows.click(player, 45, ClickType.LEFT);
        assertEquals(1, workbench.getCurrentTab());
        assertEquals(Material.OAK_PLANKS, MenuWindows.shown(player).getItem(FIRST_LISTED_CRAFT).getType());
        assertEquals(Material.OAK_PLANKS, MenuWindows.shown(player).getItem(FIRST_LISTED_CRAFT + 1).getType());
        assertNull(MenuWindows.shown(player).getItem(FIRST_LISTED_CRAFT + 2));

        MenuWindows.click(player, 7, ClickType.LEFT);
        assertEquals(0, workbench.getCurrentTab());

        player.getInventory().addItem(new ItemStack(Material.OAK_LOG, 2));
        workbench.setQuickCraftTab();
        MenuWindows.click(player, FIRST_LISTED_CRAFT, ClickType.LEFT);

        assertEquals(0, workbench.getCurrentTab());
        assertEquals(2, workbench.craftingGui.getCraftingMatrix().getItem(0).getAmount());
    }

    @Test
    @DisplayName("a recipe that needs a blueprint is blocked until one sits in the blueprint slot")
    void aBlueprintUnlocksItsRecipe() {
        when(recipe.needsBlueprint()).thenReturn(true);
        putOnGrid(0, Material.OAK_LOG, 2);
        server.getScheduler().performTicks(2);
        assertEquals("core.menu.crafting.needs-blueprint.name",
                ItemNames.of(MenuWindows.shown(player).getItem(RESULT)));

        player.setItemOnCursor(new ItemStack(Material.PAPER, 2));
        MenuWindows.click(player, BLUEPRINT, ClickType.LEFT);
        assertEquals(1, player.getItemOnCursor().getAmount());
        assertEquals(Material.PAPER, MenuWindows.shown(player).getItem(BLUEPRINT).getType());

        putOnGrid(0, Material.OAK_LOG, 3);
        server.getScheduler().performTicks(2);
        assertEquals(planks(), MenuWindows.shown(player).getItem(RESULT));
    }

    @Test
    @DisplayName("the blueprint slot takes one blueprint, refuses other items and hands it back to an empty cursor")
    void theBlueprintSlotTakesOneBlueprint() {
        player.setItemOnCursor(new ItemStack(Material.OAK_LOG, 1));
        MenuWindows.click(player, BLUEPRINT, ClickType.LEFT);
        assertEquals("Add Blueprint", ItemNames.in(workbench.craftingGui, BLUEPRINT));

        player.setItemOnCursor(new ItemStack(Material.PAPER, 1));
        MenuWindows.click(player, BLUEPRINT, ClickType.RIGHT);
        assertEquals("Add Blueprint", ItemNames.in(workbench.craftingGui, BLUEPRINT));

        MenuWindows.click(player, BLUEPRINT, ClickType.LEFT);
        assertTrue(player.getItemOnCursor().isEmpty());

        player.setItemOnCursor(new ItemStack(Material.PAPER, 1));
        MenuWindows.click(player, BLUEPRINT, ClickType.LEFT);
        assertEquals(1, player.getItemOnCursor().getAmount(), "A full slot takes nothing more");

        player.setItemOnCursor(null);
        MenuWindows.click(player, BLUEPRINT, ClickType.LEFT);
        assertEquals(Material.PAPER, player.getItemOnCursor().getType());
        assertEquals("Add Blueprint", ItemNames.in(workbench.craftingGui, BLUEPRINT));
    }

    @Test
    @DisplayName("closing the workbench hands back the grid and the blueprint")
    void closingRefundsTheGridAndBlueprint() {
        putOnGrid(3, Material.OAK_LOG, 5);
        player.setItemOnCursor(new ItemStack(Material.PAPER, 1));
        MenuWindows.click(player, BLUEPRINT, ClickType.LEFT);

        player.closeInventory();

        assertTrue(player.getInventory().contains(Material.OAK_LOG, 5));
        assertTrue(player.getInventory().contains(Material.PAPER, 1));
    }

    private CraftingManager crafting() {
        final RecipeResolver<CraftingRecipe> resolver = mock();
        when(resolver.coldLookup(any(LookupParameter[].class)))
                .thenAnswer(invocation -> CompletableFuture.completedFuture(new LinkedList<>(quickCrafts)));
        final CraftingRecipeRegistry registry = mock(CraftingRecipeRegistry.class);
        when(registry.getResolver()).thenReturn(resolver);
        final CraftingManager crafting = mock(CraftingManager.class);
        when(crafting.getRegistry()).thenReturn(registry);
        when(crafting.updateCraftingResult(any(), any())).thenAnswer(invocation -> {
            final Map<Integer, ItemInstance> grid = invocation.getArgument(1);
            return grid.isEmpty() ? null : recipe;
        });
        return crafting;
    }

    private void putOnGrid(int slot, Material material, int amount) {
        assertTrue(workbench.craftingGui.getCraftingMatrix().setItem(new PlayerUpdateReason(player, null), slot,
                new ItemStack(material, amount)));
    }

    private static ItemStack planks() {
        return new ItemStack(Material.OAK_PLANKS, 4);
    }

    private ItemInstance instance(ItemStack stack) {
        return items.factory().fromItemStack(stack.clone()).orElseThrow();
    }
}
