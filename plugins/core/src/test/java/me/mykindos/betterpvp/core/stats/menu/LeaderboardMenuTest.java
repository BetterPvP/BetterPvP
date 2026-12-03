package me.mykindos.betterpvp.core.stats.menu;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.inventory.item.Click;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;
import me.mykindos.betterpvp.core.stats.LeaderboardSync;
import me.mykindos.betterpvp.core.stats.PlayerLeaderboard;
import me.mykindos.betterpvp.core.stats.SearchOptions;
import me.mykindos.betterpvp.core.stats.filter.FilterType;
import me.mykindos.betterpvp.core.stats.filter.Filtered;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardEntry;
import me.mykindos.betterpvp.core.stats.sort.SortType;
import me.mykindos.betterpvp.core.stats.sort.Sorted;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The leaderboard menu: the top three stand on the podium and the rest below, empty places say so, the player's own
 * standing sits at the bottom, and the sort and filter buttons cycle and re-read the board.
 */
class LeaderboardMenuTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private ServerMock server;
    private PlayerMock player;
    private Points board;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer("Viewer");
        final ClientManager clients = mock(ClientManager.class);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.offline(any(UUID.class))).thenAnswer(call -> {
            final UUID id = call.getArgument(0);
            return CompletableFuture.completedFuture(Optional.of(
                    new Client(1, new Gamer(1, id.toString()), id.toString(), "Holder", Rank.PLAYER)));
        });
        board = new Points(clients);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Standings fill the podium and the rows below, places past the end are empty, and the title names the board")
    void standingsAreLaidOut() {
        board.stored(90);
        board.stored(60);
        board.load();

        final LeaderboardMenu<UUID, Long> menu = new LeaderboardMenu<>(player, board, mock(Windowed.class));
        awaitCondition(() -> lore(icon(menu, 4)).contains("Points") && lore(icon(menu, 12)).contains("Points"));

        final ItemStack first = icon(menu, 4);
        assertTrue(lore(first).contains("Points: 90"), lore(first));
        assertTrue(lore(first).contains("Player: Holder"), lore(first));
        assertTrue(lore(icon(menu, 12)).contains("Points: 60"));
        assertEquals(Material.BARRIER, icon(menu, 14).getType(), "nobody in third");
        assertEquals(Material.BARRIER, icon(menu, 43).getType(), "nobody in tenth");
        assertEquals(Material.GOLD_INGOT, icon(menu, 13).getType());
        assertEquals("core.menu.leaderboard.title", ((TranslatableComponent) menu.getTitle()).key());
        assertSame(board, menu.getLeaderboard());
        assertTrue(menu.getItem(45) != null, "a back button when there is somewhere to go back to");
    }

    @Test
    @DisplayName("The player's own standing is read for them and shown at the bottom")
    void theViewerSeesTheirOwnStanding() {
        board.storage.put(player.getUniqueId(), 42L);
        board.load();

        final LeaderboardMenu<UUID, Long> menu = new LeaderboardMenu<>(player, board, null);
        awaitCondition(() -> lore(icon(menu, 49)).contains("Points: 42"));

        assertTrue(lore(icon(menu, 49)).contains("Points: 42"), lore(icon(menu, 49)));
    }

    @Test
    @DisplayName("Cycling the sort and filter buttons changes the search, both ways round")
    void theButtonsCycle() {
        board.stored(10);
        board.load();
        final LeaderboardMenu<UUID, Long> menu = new LeaderboardMenu<>(player, board, null);
        assertEquals(TemporalSort.SEASONAL, menu.getSearchOptions().getSort());
        assertEquals(Scope.ALL, menu.getSearchOptions().getFilter());

        menu.getItem(0).handleClick(ClickType.LEFT, player, mock(InventoryClickEvent.class));
        assertEquals(TemporalSort.DAILY, menu.getSearchOptions().getSort());
        menu.getItem(0).handleClick(ClickType.LEFT, player, mock(InventoryClickEvent.class));
        assertEquals(TemporalSort.SEASONAL, menu.getSearchOptions().getSort(), "wraps round");
        menu.getItem(0).handleClick(ClickType.RIGHT, player, mock(InventoryClickEvent.class));
        assertEquals(TemporalSort.DAILY, menu.getSearchOptions().getSort());

        menu.getItem(9).handleClick(ClickType.RIGHT, player, mock(InventoryClickEvent.class));
        assertEquals(Scope.FRIENDS, menu.getSearchOptions().getFilter());
        final String lore = lore(menu.getItem(9).getItemProvider().get());
        assertTrue(lore.contains("Friends «"), lore);
        assertTrue(lore.contains("All"), lore);
    }

    @Test
    @DisplayName("Clicking a loaded standing runs its click, and an empty one does nothing")
    void clickingAStanding() {
        board.stored(10);
        board.load();
        final LeaderboardMenu<UUID, Long> menu = new LeaderboardMenu<>(player, board, null);
        awaitCondition(() -> lore(icon(menu, 4)).contains("Points"));

        menu.getItem(14).handleClick(ClickType.LEFT, player, mock(InventoryClickEvent.class));
        assertEquals(0, board.clicks.get());
        menu.getItem(4).handleClick(ClickType.LEFT, player, mock(InventoryClickEvent.class));
        assertEquals(1, board.clicks.get());
    }

    private static ItemStack icon(LeaderboardMenu<UUID, Long> menu, int slot) {
        return menu.getItem(slot).getItemProvider().get();
    }

    private static String lore(ItemStack stack) {
        final List<Component> lines = stack.getItemMeta().lore();
        return lines == null ? "" : String.join("\n", lines.stream().map(PLAIN::serialize).toList());
    }

    private static void awaitCondition(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Timed out");
            }
            Thread.onSpinWait();
        }
    }

    /** Who a board counts. */
    private enum Scope implements FilterType {
        ALL, FRIENDS;

        @Override
        public @NotNull String getName() {
            return name().charAt(0) + name().substring(1).toLowerCase();
        }
    }

    /** Points per player in memory, sortable by season or day and filterable by scope, with a click on each entry. */
    private static final class Points extends PlayerLeaderboard<Long> implements Sorted, Filtered {

        private final Map<UUID, Long> storage = new ConcurrentHashMap<>();
        private final AtomicInteger clicks = new AtomicInteger();

        Points(ClientManager clients) {
            super(mock(Database.class), mock(LeaderboardSync.class), clients);
            init();
        }

        void stored(long points) {
            storage.put(UUID.randomUUID(), points);
        }

        void load() {
            forceUpdate();
            final SearchOptions options = SearchOptions.builder().sort(TemporalSort.SEASONAL).filter(Scope.ALL).build();
            final int expected = storage.size();
            awaitCondition(() -> getTopTen(options).size() == expected);
        }

        @Override
        protected CompletableFuture<Description> describe(SearchOptions searchOptions, LeaderboardEntry<UUID, Long> value) {
            // Answered at once: a click asks for the description again and drops the click if it isn't ready yet
            final Description description = super.describe(searchOptions, value).join();
            return CompletableFuture.completedFuture(
                    description.toBuilder().clickFunction((Click click) -> clicks.incrementAndGet()).build());
        }

        @Override
        public String getName() {
            return "Points";
        }

        @Override
        public LeaderboardCategory getCategory() {
            return LeaderboardCategory.CLANS;
        }

        @Override
        public Comparator<Long> getSorter(SearchOptions searchOptions) {
            return Comparator.<Long>naturalOrder().reversed();
        }

        @Override
        protected Long join(Long value, Long add) {
            return value + add;
        }

        @Override
        protected Long fetch(@NotNull SearchOptions options, @NotNull Database database, @NotNull UUID entry) {
            return storage.getOrDefault(entry, 0L);
        }

        @Override
        protected Map<UUID, Long> fetchAll(@NotNull SearchOptions options, @NotNull Database database) {
            return new HashMap<>(storage);
        }

        @Override
        public Description getDescription() {
            return Description.builder().icon(new ItemStack(Material.PAPER)).build();
        }

        @Override
        public @NotNull SortType[] acceptedSortTypes() {
            return new SortType[]{TemporalSort.SEASONAL, TemporalSort.DAILY};
        }

        @Override
        public @NotNull FilterType[] acceptedFilters() {
            return Scope.values();
        }
    }
}
