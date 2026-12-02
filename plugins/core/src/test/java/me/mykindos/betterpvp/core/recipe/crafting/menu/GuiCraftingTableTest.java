package me.mykindos.betterpvp.core.recipe.crafting.menu;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.inventory.event.PlayerUpdateReason;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemNames;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.StubItems;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingManager;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipe;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingResult;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The crafting table shows a recipe's result and crafts it as the player takes it")
class GuiCraftingTableTest {

    private static final int RESULT = 24;

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugins;
    private StubItems items;
    private CraftingRecipe recipe;
    private CraftingManager crafting;
    private ClientManager clients;
    private GuiCraftingTable table;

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
                .add(Material.OAK_PLANKS, ItemRarity.COMMON);
        recipe = mock(CraftingRecipe.class);
        when(recipe.canCraft(any())).thenReturn(true);
        when(recipe.createResult()).thenAnswer(invocation -> instance(planks()));

        // One log in the grid makes four planks, and each craft takes one log from every slot
        crafting = mock(CraftingManager.class);
        when(crafting.updateCraftingResult(any(), any())).thenAnswer(invocation -> {
            final Map<Integer, ItemInstance> grid = invocation.getArgument(1);
            return grid.isEmpty() ? null : recipe;
        });
        when(crafting.craftItem(any(), any())).thenAnswer(invocation -> {
            final Map<Integer, ItemInstance> grid = invocation.getArgument(1);
            if (grid.isEmpty()) {
                return null;
            }
            final Map<Integer, ItemInstance> left = new HashMap<>();
            grid.forEach((slot, log) -> {
                final int amount = log.getItemStack().getAmount() - 1;
                if (amount > 0) {
                    left.put(slot, instance(new ItemStack(Material.OAK_LOG, amount)));
                }
            });
            return new CraftingResult(instance(planks()), left);
        });
        clients = mock(ClientManager.class);

        table = new GuiCraftingTable(crafting, items.factory(), clients);
        table.show(player);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the result appears a moment after the grid changes, so quick moves are matched once")
    void theResultAppearsAfterTheGridSettles() {
        putLogs(2);
        assertNull(table.resultInventory.getItem(0));

        server.getScheduler().performTicks(2);

        assertEquals(planks(), table.resultInventory.getItem(0));
        assertEquals(Material.OAK_PLANKS, MenuWindows.shown(player).getItem(RESULT).getType());
    }

    @Test
    @DisplayName("taking the result crafts it once, takes a log, counts the craft and offers the next result")
    void takingTheResultCraftsOnce() {
        putLogs(2);
        server.getScheduler().performTicks(2);

        MenuWindows.click(player, RESULT, ClickType.LEFT);

        assertEquals(planks(), player.getItemOnCursor());
        assertEquals(1, table.craftingMatrix.getItem(0).getAmount());
        assertEquals(planks(), table.resultInventory.getItem(0));
        verify(clients).incrementStat(eq(player), any(IStat.class), eq(1L));
    }

    @Test
    @DisplayName("clicking the result with the same item on the cursor crafts nothing if the stack would overflow")
    void aFullCursorCraftsNothing() {
        putLogs(2);
        server.getScheduler().performTicks(2);
        player.setItemOnCursor(new ItemStack(Material.OAK_PLANKS, 62));

        MenuWindows.click(player, RESULT, ClickType.LEFT);

        assertEquals(62, player.getItemOnCursor().getAmount());
        assertEquals(2, table.craftingMatrix.getItem(0).getAmount());
        verify(crafting, never()).craftItem(any(), any());
    }

    @Test
    @Disabled("CLANS-286: InvUI's left click puts the cursor back to its old amount after the merge, so the craft is lost")
    @DisplayName("clicking the result with the same item on the cursor adds the crafted items to it")
    void clickingWithTheSameItemMergesIntoTheCursor() {
        putLogs(2);
        server.getScheduler().performTicks(2);
        player.setItemOnCursor(new ItemStack(Material.OAK_PLANKS, 4));

        MenuWindows.click(player, RESULT, ClickType.LEFT);

        assertEquals(1, table.craftingMatrix.getItem(0).getAmount());
        assertEquals(8, player.getItemOnCursor().getAmount());
    }

    @Test
    @DisplayName("shift clicking crafts until the grid runs out and puts everything in the player's inventory")
    void shiftClickingCraftsEverything() {
        putLogs(3);
        server.getScheduler().performTicks(2);

        MenuWindows.click(player, RESULT, ClickType.SHIFT_LEFT);

        assertTrue(player.getInventory().contains(Material.OAK_PLANKS, 12));
        assertNull(table.craftingMatrix.getItem(0));
        verify(clients, times(3)).incrementStat(eq(player), any(IStat.class), eq(1L));
    }

    @Test
    @DisplayName("a right click on the result crafts nothing")
    void aRightClickCraftsNothing() {
        putLogs(2);
        server.getScheduler().performTicks(2);

        MenuWindows.click(player, RESULT, ClickType.RIGHT);

        assertEquals(2, table.craftingMatrix.getItem(0).getAmount());
        verify(crafting, never()).craftItem(any(), any());
    }

    @Test
    @DisplayName("a recipe the player can't craft shows a barrier that can't be taken")
    void aRecipeThePlayerCantCraftIsBlocked() {
        when(recipe.canCraft(any())).thenReturn(false);
        putLogs(2);
        server.getScheduler().performTicks(2);

        assertEquals("core.menu.crafting.cannot-craft.name", ItemNames.of(table.resultInventory.getItem(0)));

        MenuWindows.click(player, RESULT, ClickType.LEFT);

        assertTrue(player.getItemOnCursor().isEmpty());
        verify(crafting, never()).craftItem(any(), any());
    }

    @Test
    @DisplayName("a recipe that needs a blueprint shows a barrier when the table holds none")
    void aRecipeThatNeedsABlueprintIsBlocked() {
        when(recipe.needsBlueprint()).thenReturn(true);
        putLogs(2);
        server.getScheduler().performTicks(2);

        assertEquals("core.menu.crafting.needs-blueprint.name", ItemNames.of(table.resultInventory.getItem(0)));

        MenuWindows.click(player, RESULT, ClickType.SHIFT_LEFT);

        verify(clients, never()).incrementStat(any(), any(IStat.class), anyLong());
    }

    @Test
    @DisplayName("closing the table hands back what was left in the grid")
    void closingRefundsTheGrid() {
        putLogs(5);

        player.closeInventory();

        assertTrue(player.getInventory().contains(Material.OAK_LOG, 5));
    }

    private void putLogs(int amount) {
        assertTrue(table.craftingMatrix.setItem(new PlayerUpdateReason(player, null), 0,
                new ItemStack(Material.OAK_LOG, amount)));
    }

    private static ItemStack planks() {
        return new ItemStack(Material.OAK_PLANKS, 4);
    }

    private ItemInstance instance(ItemStack stack) {
        return items.factory().fromItemStack(stack.clone()).orElseThrow();
    }
}
