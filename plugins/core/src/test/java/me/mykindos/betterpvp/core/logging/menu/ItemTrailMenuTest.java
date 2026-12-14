package me.mykindos.betterpvp.core.logging.menu;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.logging.item.ItemTrailStep;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.item.ItemEventRepository;
import me.mykindos.betterpvp.core.logging.menu.button.LocationButton;
import me.mykindos.betterpvp.core.logging.menu.button.PlayerItemButton;
import me.mykindos.betterpvp.core.logging.menu.button.UUIDItemButton;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Staff read an item's or a player's trail in a menu: every step of it, newest first, narrowed by action or by one
 * value of a context, and reloaded on demand. From a step they move on to the trail of the player or item it is about,
 * or to where it happened.
 */
class ItemTrailMenuTest {

    private static final String ITEM = "item-1";
    private static final String ALICE = "aaaa-alice";
    private static final String BOB = "bbbb-bob";
    private static final int FIRST = 10;
    private static final int SECOND = 11;
    private static final int THIRD = 12;
    private static final int ACTION = 6;
    private static final int CATEGORY = 7;
    private static final int VALUE = 8;
    private static final int REFRESH = 44;

    private final ItemEventRepository repository = mock(ItemEventRepository.class);
    // A core that isn't enabled runs its tasks straight away, so each load lands before the call returns
    private final Core core = mock(Core.class);
    private final List<ItemTrailStep> stored = new CopyOnWriteArrayList<>();
    // The common pool is held busy, so anything the menu hands to it only runs after the test has looked
    private final CountDownLatch release = new CountDownLatch(1);
    private ServerMock server;
    private PlayerMock staff;
    // The item formatters find core through JavaPlugin, which only knows plugins MockBukkit loaded
    private MockedStatic<JavaPlugin> plugins;

    @BeforeEach
    void setUp() {
        for (int worker = 0; worker < ForkJoinPool.getCommonPoolParallelism(); worker++) {
            ForkJoinPool.commonPool().execute(() -> {
                try {
                    release.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        // The repository schedules the menu's loads, on a core that runs them straight away
        doAnswer(call -> {
            UtilServer.runTaskAsync(core, call.<Runnable>getArgument(0));
            return null;
        }).when(repository).runAsync(Mockito.any());
        doAnswer(call -> {
            UtilServer.runTask(core, call.<Runnable>getArgument(0));
            return null;
        }).when(repository).runSync(Mockito.any());
        MenuWindows.open();
        final WorldMock world = server.addSimpleWorld("logs");
        staff = server.addPlayer();
        staff.teleport(new Location(world, 0, 64, 0));
        stored.add(log("ITEM_LOGIN", ALICE, "Alice", 200));
        stored.add(log("ITEM_LOGOUT", BOB, "Bob", 100));
        when(repository.trail(LogContext.ITEM, ITEM)).thenAnswer(call -> List.copyOf(stored));
    }

    @AfterEach
    void tearDown() {
        release.countDown();
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    void theMenuListsEveryStepOfTheItem() {
        open();

        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == Material.RED_BED);
        assertNull(MenuWindows.shown(staff).getItem(THIRD));
        assertEquals(Material.EMERALD_BLOCK, material(REFRESH));
    }

    @Test
    void choosingAnActionShowsOnlyItsSteps() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        // The actions sort as All, ITEM_LOGIN, ITEM_LOGOUT
        MenuWindows.click(staff, ACTION, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == null);

        MenuWindows.click(staff, ACTION, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);

        MenuWindows.click(staff, ACTION, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == Material.RED_BED);

        MenuWindows.click(staff, ACTION, ClickType.RIGHT);
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);
    }

    @Test
    void choosingAContextAndOneOfItsValuesShowsOnlyMatchingSteps() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        // The categories sort as All, Client, ClientName, Item, ItemName, so going on once picks Client, whose values
        // sort as Alice's id then Bob's
        MenuWindows.click(staff, CATEGORY, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == null);

        MenuWindows.click(staff, VALUE, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);

        MenuWindows.click(staff, VALUE, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == null);

        MenuWindows.click(staff, VALUE, ClickType.RIGHT);
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);
    }

    @Test
    void aContextEveryStepSharesKeepsThemAll() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        // Going back once wraps to ItemName, which every step of the item shares
        MenuWindows.click(staff, CATEGORY, ClickType.RIGHT);

        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == Material.RED_BED);
    }

    @Test
    void choosingAValueWhileShowingEverythingDoesNothing() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        MenuWindows.click(staff, VALUE, ClickType.LEFT);
        MenuWindows.click(staff, VALUE, ClickType.RIGHT);

        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == Material.RED_BED);
    }

    @Test
    void refreshingPicksUpNewSteps() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);
        stored.add(log("ITEM_LOGIN", BOB, "Bob", 50));

        MenuWindows.click(staff, REFRESH, ClickType.LEFT);

        assertShows(() -> material(THIRD) == Material.LIME_BED);
        assertEquals(Material.EMERALD_BLOCK, material(REFRESH), "the refresh button is ready again");
    }

    @Test
    void aFailedLoadShowsAnError() {
        when(repository.trail(anyString(), anyString())).thenThrow(new IllegalStateException("database is down"));

        open();

        assertShows(() -> material(FIRST) == Material.BARRIER);
    }

    @Test
    void clickingAStepListsItsItemPlayerAndPlace() {
        open();
        assertShows(() -> material(FIRST) == Material.LIME_BED);
        final Inventory trail = MenuWindows.shown(staff);

        MenuWindows.click(staff, FIRST, ClickType.LEFT);

        assertNotSame(trail, MenuWindows.shown(staff), "the step's own menu opened");
        assertEquals(Material.IRON_SWORD, material(FIRST));
        assertEquals(Material.PLAYER_HEAD, material(SECOND));
        assertEquals(Material.GRASS_BLOCK, material(THIRD));
    }

    @Test
    void aStepsPlayerItemAndPlaceAreListed() {
        showStepMenu();

        assertEquals(Material.IRON_SWORD, material(FIRST));
        assertEquals(Material.PLAYER_HEAD, material(SECOND));
        assertEquals(Material.GRASS_BLOCK, material(THIRD));
    }

    @Test
    void thePlaceOfAStepCanBeSentOrVisited() {
        showStepMenu();

        MenuWindows.click(staff, THIRD, ClickType.LEFT);
        assertNotNull(staff.nextComponentMessage(), "the location is sent in chat");

        MenuWindows.click(staff, THIRD, ClickType.RIGHT);
        assertEquals(new Location(staff.getWorld(), 4.5, 64.5, 5.5), staff.getLocation());
    }

    @Test
    void thePlayerOfAStepOpensTheirOwnStepsNewestFirst() {
        when(repository.trail(LogContext.CLIENT, ALICE)).thenAnswer(call -> List.of(stored.getFirst()));
        when(repository.trail(LogContext.TARGET_CLIENT, ALICE))
                .thenAnswer(call -> List.of(log("ITEM_LOGOUT", BOB, "Bob", 300)));
        showStepMenu();

        MenuWindows.click(staff, SECOND, ClickType.LEFT);

        // The steps done to Alice come in too
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == Material.LIME_BED);
    }

    @Test
    void theItemOfAStepOpensItsTrail() {
        when(repository.trail(LogContext.ITEM, ITEM)).thenAnswer(call -> List.of(stored.get(1)));
        showStepMenu();

        MenuWindows.click(staff, FIRST, ClickType.LEFT);

        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);
    }

    @Test
    void aStepWithNoPlayerOrWorldSaysSo() {
        final PlayerItemButton nobody = new PlayerItemButton("NULL", null, "Player", repository,
                mock(Windowed.class));
        final LocationButton unloaded = new LocationButton(new Location(null, 1, 2, 3), true, mock(Windowed.class));

        assertEquals(Material.SKELETON_SKULL, nobody.getItemProvider().get().getType());
        assertEquals(Material.GRASS_BLOCK, unloaded.getItemProvider().get().getType());
    }

    private void open() {
        new ItemTrailMenu("Sword", LogContext.ITEM, ITEM, repository, null).show(staff);
    }

    private void showStepMenu() {
        final Windowed previous = mock(Windowed.class);
        new ItemStepMenu("Item", List.of(
                new UUIDItemButton("Sword", ITEM, repository, previous),
                new PlayerItemButton("Alice", ALICE, "Player", repository, previous),
                new LocationButton(new Location(staff.getWorld(), 4, 64, 5), true, previous)),
                previous).show(staff);
    }

    private Material material(int slot) {
        final ItemStack item = MenuWindows.shown(staff).getItem(slot);
        return item == null ? null : item.getType();
    }

    private static ItemTrailStep log(String action, String client, String name, long timestamp) {
        final HashMap<String, String> context = new HashMap<>();
        context.put(LogContext.CLIENT, client);
        context.put(LogContext.CLIENT_NAME, name);
        context.put(LogContext.ITEM, ITEM);
        context.put(LogContext.ITEM_NAME, "Sword");
        context.put(LogContext.LOCATION, "(logs, 4, 64, 5)");
        return new ItemTrailStep(action, timestamp, context);
    }

    private void assertShows(BooleanSupplier condition) {
        if (condition.getAsBoolean()) {
            return;
        }
        final List<Material> shown = new ArrayList<>();
        for (int slot = FIRST; slot <= THIRD; slot++) {
            shown.add(material(slot));
        }
        fail("the menu doesn't show what was expected, its first row holds " + shown);
    }
}
