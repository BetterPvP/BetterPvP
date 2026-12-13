package me.mykindos.betterpvp.core.stats;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardEntry;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.stats.sort.SortType;
import me.mykindos.betterpvp.core.stats.sort.Sorted;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A leaderboard keeps the top ten for each sort it accepts: it reads them from storage, adds to or overwrites a
 * player's score, reports where they landed, keeps no more than ten, and announces a new seasonal leader.
 */
class LeaderboardTest {

    private static final SearchOptions SEASONAL = SearchOptions.builder().sort(TemporalSort.SEASONAL).build();
    private static final SearchOptions DAILY = SearchOptions.builder().sort(TemporalSort.DAILY).build();

    private ServerMock server;
    private LeaderboardSync sync;
    private ClientManager clients;
    private Points board;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        sync = mock(LeaderboardSync.class);
        clients = mock(ClientManager.class);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.offline(any(UUID.class))).thenAnswer(call -> {
            final UUID id = call.getArgument(0);
            return CompletableFuture.completedFuture(Optional.of(
                    new Client(1, new Gamer(1, id.toString()), id.toString(), "Named", Rank.PLAYER)));
        });
        board = new Points(clients, sync);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A refresh reads the top entries for every sort, highest first")
    void aRefreshLoadsTheTopTen() {
        final UUID first = board.stored(50L);
        final UUID second = board.stored(30L);
        board.stored(10L);

        board.load();

        final List<LeaderboardEntry<UUID, Long>> top = List.copyOf(board.getTopTen(SEASONAL));
        assertEquals(3, top.size());
        assertEquals(first, top.get(0).getKey());
        assertEquals(second, top.get(1).getKey());
        assertEquals(3, board.getTopTen(DAILY).size());
    }

    @Test
    @DisplayName("Options the board doesn't accept are refused")
    void unknownOptionsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> board.getTopTen(SearchOptions.EMPTY));
        assertThrows(NullPointerException.class, () -> board.getTopTen(null));
    }

    @Test
    @DisplayName("Replacing a score moves the player and reports their new place, and an unchanged place reports nothing")
    void computeReportsTheNewPlace() {
        board.stored(50L);
        board.stored(30L);
        board.load();
        final UUID climber = UUID.randomUUID();

        final Map<SearchOptions, Integer> placed = board.compute(climber, 40L);
        assertEquals(2, placed.get(SEASONAL));
        verify(sync).changed(board);

        assertEquals(Map.of(SEASONAL, 1, DAILY, 1), board.compute(climber, 60L));
        assertTrue(board.compute(climber, 60L).isEmpty(), "already first");
    }

    @Test
    @DisplayName("Only ten stay on the board, so the eleventh is dropped and a low score doesn't get on")
    void onlyTenStay() {
        for (long score = 10; score <= 100; score += 10) {
            board.stored(score);
        }
        board.load();

        assertTrue(board.compute(UUID.randomUUID(), 5L).isEmpty());
        assertEquals(10, board.getTopTen(SEASONAL).size());
        assertEquals(1, board.compute(UUID.randomUUID(), 1_000L).get(SEASONAL));
        assertEquals(10, board.getTopTen(SEASONAL).size());
        assertEquals(20L, board.getTopTen(SEASONAL).last().getValue());
    }

    @Test
    @DisplayName("Adding joins the new score to what the player already has, on the board or in storage")
    void addingJoinsScores() {
        final UUID listed = board.stored(50L);
        final UUID unlisted = UUID.randomUUID();
        board.load();
        board.storage.put(unlisted, 45L);

        assertTrue(board.add(listed, 5L).join().isEmpty(), "still first, so no new place to report");
        assertEquals(55L, board.getEntryData(SEASONAL, listed).join());
        assertEquals(2, board.add(unlisted, 5L).join().get(SEASONAL));
        assertEquals(50L, board.getEntryData(SEASONAL, unlisted).join());

        final UUID absent = UUID.randomUUID();
        assertEquals(0L, board.getEntryData(SEASONAL, absent).join(), "read from storage when not on the board");
    }

    @Test
    @DisplayName("A player's own data is read from storage, and describing an entry names the player")
    void playerDataAndDescriptions() {
        final UUID player = board.stored(70L);
        board.load();

        final Optional<LeaderboardEntry<UUID, Long>> data = board.getPlayerData(player, SEASONAL).join();
        assertEquals(70L, data.orElseThrow().getValue());

        final Description description = board.getDescription(SEASONAL, data.get()).join();
        assertEquals(Component.text("Named"), description.getProperties().get("Player"));
        assertEquals(Component.text("70"), description.getProperties().get("Points"));
        assertTrue(description.getIcon().get().getType().name().endsWith("_HEAD"), "shown with a head");
    }

    @Test
    @DisplayName("Reaching first place in the season is announced, and nothing else is")
    void aNewSeasonalLeaderIsAnnounced() {
        final PlayerMock player = server.addPlayer("Leader");
        final PlayerMock watcher = server.addPlayer("Watcher");

        board.attemptAnnounce(player, Map.of(SEASONAL, 1));
        assertTrue(keys(watcher).isEmpty(), "not loaded yet");

        board.load();
        board.attemptAnnounce(player, Map.of(SEASONAL, 2));
        board.attemptAnnounce(player, Map.of(DAILY, 1));
        board.attemptAnnounce(player, Map.of());
        assertTrue(keys(watcher).isEmpty());

        board.setViewable(false);
        board.attemptAnnounce(player, Map.of(SEASONAL, 1));
        assertTrue(keys(watcher).isEmpty(), "a hidden board says nothing");
        board.setViewable(true);
        board.attemptAnnounce(player, Map.of(SEASONAL, 1));
        assertEquals(List.of("core.leaderboard.seasonal-reached"), keys(watcher));
        verify(sync, never()).changed(any());
    }

    @Test
    @DisplayName("The manager finds boards by key or name, ignoring case, and lists only the viewable ones")
    void theManagerListsViewableBoards() {
        final LeaderboardManager manager = new ConstructorGraph(Map.of()).get(LeaderboardManager.class);
        manager.addObject("points", board);

        assertEquals(Optional.of(board), manager.getObject("POINTS"));
        assertEquals(Optional.of(board), manager.getViewableByName("points"));
        assertEquals(Map.of("Points", board), manager.getViewable());
        assertEquals(Map.of("Points", board), manager.getViewable(LeaderboardCategory.CLANS));
        assertTrue(manager.getViewable(LeaderboardCategory.CHAMPIONS).isEmpty());

        board.setViewable(false);
        assertFalse(manager.getViewableByName("points").isPresent());
        assertTrue(manager.getViewable().isEmpty());
    }

    private static List<String> keys(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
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

    /** A board of points per player, kept in memory in place of the database. */
    private static final class Points extends PlayerLeaderboard<Long> implements Sorted {

        private final Map<UUID, Long> storage = new ConcurrentHashMap<>();

        Points(ClientManager clients, LeaderboardSync sync) {
            super(mock(Database.class), sync, clients);
            init();
        }

        UUID stored(long points) {
            final UUID id = UUID.randomUUID();
            storage.put(id, points);
            return id;
        }

        void load() {
            forceUpdate();
            awaitCondition(() -> storage.isEmpty() || getTopTen(SEASONAL).size() == Math.min(10, storage.size())
                    && getTopTen(DAILY).size() == Math.min(10, storage.size()));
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
    }
}
