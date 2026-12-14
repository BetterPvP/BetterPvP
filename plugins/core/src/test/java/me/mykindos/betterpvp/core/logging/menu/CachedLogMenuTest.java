package me.mykindos.betterpvp.core.logging.menu;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.menu.button.LocationButton;
import me.mykindos.betterpvp.core.logging.menu.button.PlayerItemButton;
import me.mykindos.betterpvp.core.logging.menu.button.UUIDItemButton;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Staff read a clan's or a player's history in a log menu: every log for it, newest first, narrowed by action or by
 * one value of a context, and reloaded on demand. From a log they move on to the history of the player or item it is
 * about, or to where it happened.
 */
class CachedLogMenuTest {

    private static final String CLAN = "clan-1";
    private static final String ALICE = "aaaa-alice";
    private static final String BOB = "bbbb-bob";
    private static final int FIRST = 10;
    private static final int SECOND = 11;
    private static final int THIRD = 12;
    private static final int ACTION = 6;
    private static final int CATEGORY = 7;
    private static final int VALUE = 8;
    private static final int REFRESH = 44;

    private final LogRepository repository = mock(LogRepository.class);
    // A core that isn't enabled runs its tasks straight away, so each load lands before the call returns
    private final Core core = mock(Core.class);
    private final List<CachedLog> stored = new CopyOnWriteArrayList<>();
    // The common pool is held busy, so anything the menu hands to it only runs after the test has looked
    private final CountDownLatch release = new CountDownLatch(1);
    private ServerMock server;
    private PlayerMock staff;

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
        MenuWindows.open();
        final WorldMock world = server.addSimpleWorld("logs");
        staff = server.addPlayer();
        staff.teleport(new Location(world, 0, 64, 0));
        stored.add(log("CLAN_JOIN", ALICE, "Alice", 200));
        stored.add(log("CLAN_LEAVE", BOB, "Bob", 100));
        doAnswer(call -> {
            UtilServer.runTaskAsync(core, call.getArgument(0));
            return null;
        }).when(repository).runAsync(any());
        doAnswer(call -> {
            UtilServer.runTask(core, call.getArgument(0));
            return null;
        }).when(repository).runSync(any());
        when(repository.getLogsWithContextAndAction(eq(LogContext.CLAN), eq(CLAN), any()))
                .thenAnswer(call -> new ArrayList<>(stored));
        when(repository.getLogsWithContextAndAction(eq(LogContext.TARGET_CLAN), eq(CLAN), any()))
                .thenAnswer(call -> new ArrayList<>());
    }

    @AfterEach
    void tearDown() {
        release.countDown();
        MockBukkit.unmock();
    }

    @Test
    void theMenuListsEveryLogForTheClan() {
        open();

        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == Material.RED_BED);
        assertNull(MenuWindows.shown(staff).getItem(THIRD));
        assertEquals(Material.EMERALD_BLOCK, material(REFRESH));
    }

    @Test
    void choosingAnActionShowsOnlyItsLogs() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        // The actions sort as All, CLAN_JOIN, CLAN_LEAVE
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
    void choosingAContextAndOneOfItsValuesShowsOnlyMatchingLogs() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        // The categories sort as All, Clan, ClanName, Client, ClientName, so going back once wraps to ClientName,
        // whose values sort as Alice then Bob
        MenuWindows.click(staff, CATEGORY, ClickType.RIGHT);
        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == null);

        MenuWindows.click(staff, VALUE, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);

        MenuWindows.click(staff, VALUE, ClickType.LEFT);
        assertShows(() -> material(FIRST) == Material.LIME_BED && material(SECOND) == null);

        MenuWindows.click(staff, VALUE, ClickType.RIGHT);
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);
    }

    @Test
    void aContextEveryLogSharesKeepsThemAll() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);

        MenuWindows.click(staff, CATEGORY, ClickType.LEFT);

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
    void refreshingPicksUpNewLogs() {
        open();
        assertShows(() -> material(SECOND) == Material.RED_BED);
        stored.add(log("CLAN_JOIN", BOB, "Bob", 50));

        MenuWindows.click(staff, REFRESH, ClickType.LEFT);

        assertShows(() -> material(THIRD) == Material.LIME_BED);
        assertEquals(Material.EMERALD_BLOCK, material(REFRESH), "the refresh button is ready again");
    }

    @Test
    void aFailedLoadShowsAnError() {
        when(repository.getLogsWithContextAndAction(anyString(), anyString(), any()))
                .thenThrow(new IllegalStateException("database is down"));

        open();

        assertShows(() -> material(FIRST) == Material.BARRIER);
    }

    @Test
    void aLogWithNothingBehindItStaysPut() {
        open();
        assertShows(() -> material(FIRST) == Material.LIME_BED);

        final Inventory before = MenuWindows.shown(staff);

        MenuWindows.click(staff, FIRST, ClickType.LEFT);

        assertSame(before, MenuWindows.shown(staff), "no other menu opened");
        assertEquals(Material.LIME_BED, material(FIRST));
    }

    @Test
    void aLogsPlayerItemAndPlaceAreListed() {
        showRepositoryMenu();

        assertEquals(Material.IRON_SWORD, material(FIRST));
        assertEquals(Material.PLAYER_HEAD, material(SECOND));
        assertEquals(Material.GRASS_BLOCK, material(THIRD));
    }

    @Test
    void thePlaceOfALogCanBeSentOrVisited() {
        showRepositoryMenu();

        MenuWindows.click(staff, THIRD, ClickType.LEFT);
        assertNotNull(staff.nextComponentMessage(), "the location is sent in chat");

        MenuWindows.click(staff, THIRD, ClickType.RIGHT);
        assertEquals(new Location(staff.getWorld(), 4.5, 64.5, 5.5), staff.getLocation());
    }

    @Test
    void thePlayerOfALogOpensTheirOwnHistoryNewestFirst() {
        when(repository.getLogsWithContextAndAction(eq(LogContext.CLIENT), eq(ALICE), any()))
                .thenAnswer(call -> new ArrayList<>(List.of(stored.getFirst())));
        when(repository.getLogsWithContextAndAction(eq(LogContext.TARGET_CLIENT), eq(ALICE), any()))
                .thenAnswer(call -> new ArrayList<>(List.of(log("CLAN_LEAVE", BOB, "Bob", 300))));
        showRepositoryMenu();

        MenuWindows.click(staff, SECOND, ClickType.LEFT);

        // The logs where Alice is the target come in too
        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == Material.LIME_BED);
    }

    @Test
    void anItemOfALogOpensItsHistory() {
        when(repository.getLogsWithContextAndAction(eq(LogContext.ITEM), eq("item-1"), any()))
                .thenAnswer(call -> new ArrayList<>(List.of(stored.get(1))));
        showRepositoryMenu();

        MenuWindows.click(staff, FIRST, ClickType.LEFT);

        assertShows(() -> material(FIRST) == Material.RED_BED && material(SECOND) == null);
    }

    @Test
    void aLogWithNoPlayerOrWorldSaysSo() {
        final PlayerItemButton nobody = new PlayerItemButton("NULL", null, "Player", repository,
                mock(Windowed.class));
        final LocationButton unloaded = new LocationButton(new Location(null, 1, 2, 3), true, mock(Windowed.class));

        assertEquals(Material.SKELETON_SKULL, nobody.getItemProvider().get().getType());
        assertEquals(Material.GRASS_BLOCK, unloaded.getItemProvider().get().getType());
    }

    private void open() {
        new CachedLogMenu("Clan history", LogContext.CLAN, CLAN, "CLAN_", CachedLogMenu.CLANS_ADMIN, repository,
                null).show(staff);
    }

    private void showRepositoryMenu() {
        final Windowed previous = mock(Windowed.class);
        new LogRepositoryMenu("Item", List.of(
                new UUIDItemButton("Sword", "item-1", repository, previous),
                new PlayerItemButton("Alice", ALICE, "Player", repository, previous),
                new LocationButton(new Location(staff.getWorld(), 4, 64, 5), true, previous)),
                previous).show(staff);
    }

    private Material material(int slot) {
        final ItemStack item = MenuWindows.shown(staff).getItem(slot);
        return item == null ? null : item.getType();
    }

    private static CachedLog log(String action, String client, String name, long timestamp) {
        final HashMap<String, String> context = new HashMap<>();
        context.put(LogContext.CLIENT, client);
        context.put(LogContext.CLIENT_NAME, name);
        context.put(LogContext.CLAN, CLAN);
        context.put(LogContext.CLAN_NAME, "Wolves");
        return new CachedLog("", action, timestamp, context);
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
