package me.mykindos.betterpvp.core.combat.stats.impl;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.events.KillContributionEvent;
import me.mykindos.betterpvp.core.combat.stats.KillEventListener;
import me.mykindos.betterpvp.core.combat.stats.model.CombatData;
import me.mykindos.betterpvp.core.combat.stats.model.CombatSort;
import me.mykindos.betterpvp.core.combat.stats.model.Contribution;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;
import me.mykindos.betterpvp.core.stats.LeaderboardSync;
import me.mykindos.betterpvp.core.stats.SearchOptions;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardEntry;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A kill from the damage log to the leaderboard: the death becomes a kill with each attacker's share of the damage,
 * the killer takes rating from the victim, everyone's stats are written to Postgres and read back, and the combat
 * leaderboard ranks players by each of its sorts.
 */
class CombatStatsTest {

    private static final Realm REALM = new Realm(1, new Server(1, "clans-1"), new Season(1, "Season 1", LocalDate.now()));
    private static final AtomicLong IDS = new AtomicLong(20_000);

    private static Database database;
    private static Realm realmBefore;

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private GlobalCombatStatsRepository repository;
    private GlobalCombatLeaderboard leaderboard;
    private DamageLogManager logs;
    private DamageCauseRegistry causes;
    private Plugin plugin;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "combat_stats");
        realmBefore = Core.getCurrentRealm();
        Core.setCurrentRealm(REALM);
    }

    @AfterAll
    static void stop() {
        Core.setCurrentRealm(realmBefore);
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        final ClientManager clients = mock(ClientManager.class);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.offline(any(UUID.class))).thenAnswer(call -> {
            final UUID id = call.getArgument(0);
            return CompletableFuture.completedFuture(Optional.of(
                    new Client(1, new Gamer(1, id.toString()), id.toString(), "Fighter", Rank.PLAYER)));
        });
        final ConstructorGraph graph = new ConstructorGraph(Map.of(Core.class, core, Database.class, database,
                ClientManager.class, clients, LeaderboardSync.class, mock(LeaderboardSync.class)));
        repository = graph.get(GlobalCombatStatsRepository.class);
        leaderboard = graph.get(GlobalCombatLeaderboard.class);
        logs = graph.get(DamageLogManager.class);
        causes = graph.get(DamageCauseRegistry.class);
        server.getPluginManager().registerEvents(graph.get(KillEventListener.class), plugin);
        server.getPluginManager().registerEvents(graph.get(GlobalCombatListener.class), plugin);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("An even fight moves 15 rating, the killer's streak grows and the victim's resets, and helpers get assists")
    void aKillMovesRatingAndStreaks() {
        final GlobalCombatData killer = new GlobalCombatData(UUID.randomUUID());
        final GlobalCombatData victim = new GlobalCombatData(UUID.randomUUID());
        final GlobalCombatData helper = new GlobalCombatData(UUID.randomUUID());
        victim.setKillStreak(4);

        victim.killed(1L, killer, Map.of(killer, contribution(killer, 0.7f), helper, contribution(helper, 0.3f)));

        assertEquals(15, CombatData.getRatingDelta(new GlobalCombatData(UUID.randomUUID()), new GlobalCombatData(UUID.randomUUID())));
        assertEquals(1_515, killer.getRating());
        assertEquals(1_485, victim.getRating());
        assertEquals(1, killer.getKills());
        assertEquals(1, killer.getHighestKillStreak());
        assertEquals(0, victim.getKillStreak());
        assertEquals(1, victim.getDeaths());
        assertEquals(1, helper.getAssists());
        assertEquals(0, killer.getAssists(), "the killer gets the kill, not an assist");
        assertEquals(1f, killer.getKillDeathRatio());
        assertEquals(0f, victim.getKillDeathRatio());
        assertEquals(8, killer.getDescription().length);

        final GlobalCombatData weak = new GlobalCombatData(UUID.randomUUID());
        weak.setRating(1_000);
        final GlobalCombatData strong = new GlobalCombatData(UUID.randomUUID());
        strong.setRating(2_000);
        assertTrue(CombatData.getRatingDelta(weak, strong) > 25, "beating a far better player is worth nearly 30");
        assertTrue(CombatData.getRatingDelta(strong, weak) < 5, "beating a far worse player is worth almost nothing");
        assertThrows(IllegalArgumentException.class, () -> victim.killed(2L, killer, Map.of(helper, contribution(helper, 1f))));
    }

    @Test
    @DisplayName("A player's death becomes a kill split by damage, saved to the database and read back for everyone")
    void aDeathIsRecordedAndReadBack() {
        database.getDslContext().execute("DELETE FROM kills");
        final PlayerMock killer = player("Killer");
        final PlayerMock helper = player("Helper");
        final PlayerMock victim = player("Victim");
        // The last player to hit is the killer
        logs.add(victim, new DamageLog(helper, causes.fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 8, new String[0]));
        logs.add(victim, new DamageLog(killer, causes.fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 12, new String[0]));

        victim.setHealth(0);

        // Read from the fired events, since a listener in the combat package would count as one of its features
        final KillContributionEvent kill = server.getPluginManager().getFiredEvents()
                .filter(KillContributionEvent.class::isInstance).map(KillContributionEvent.class::cast)
                .findFirst().orElseThrow();
        assertEquals(killer, kill.getKiller());
        assertEquals(0.6f, kill.getContributions().get(killer).getPercentage(), 1e-4);
        assertEquals(0.4f, kill.getContributions().get(helper).getPercentage(), 1e-4);
        kill.getSavePromise().orTimeout(10, TimeUnit.SECONDS).join();
        awaitCondition(() -> count("SELECT COUNT(*) FROM kills") == 1 && count("SELECT COUNT(*) FROM kill_contributions") == 1);

        // The victim's row is written straight away, the others' with the next periodic save
        repository.saveAll(false);
        awaitCondition(() -> hasStats(killer) && hasStats(helper));
        final GlobalCombatData killerData = repository.fetchDataAsync(killer.getUniqueId()).join();
        assertEquals(1, killerData.getKills());
        assertEquals(1_515, killerData.getRating());
        assertEquals(1, killerData.getKillStreak());
        final GlobalCombatData victimData = repository.fetchDataAsync(victim.getUniqueId()).join();
        assertEquals(1, victimData.getDeaths());
        assertEquals(1_485, victimData.getRating());
        assertEquals(1, repository.fetchDataAsync(helper.getUniqueId()).join().getAssists());
    }

    @Test
    @DisplayName("The combat leaderboard ranks players by rating, kills and the rest, and describes the chosen sort first")
    void theLeaderboardRanksBySort() {
        database.getDslContext().execute("DELETE FROM combat_stats");
        final UUID top = stats(1_700, 3);
        final UUID middle = stats(1_600, 9);
        final UUID bottom = stats(1_400, 1);

        leaderboard.forceUpdate();
        final SearchOptions rating = SearchOptions.builder().sort(CombatSort.RATING).build();
        final SearchOptions killstreak = SearchOptions.builder().sort(CombatSort.KILLSTREAK).build();
        awaitCondition(() -> leaderboard.getTopTen(rating).size() == 3 && leaderboard.getTopTen(killstreak).size() == 3);

        assertEquals(List.of(top, middle, bottom), keys(leaderboard.getTopTen(rating)));
        assertEquals(List.of(middle, top, bottom), keys(leaderboard.getTopTen(killstreak)));
        assertEquals("Combat", leaderboard.getName());
        assertEquals(LeaderboardCategory.CHAMPIONS, leaderboard.getCategory());
        assertEquals(CombatSort.values().length, leaderboard.acceptedSortTypes().length);
        assertNotNull(leaderboard.getDescription().getIcon());

        final LeaderboardEntry<UUID, CombatData> first = leaderboard.getTopTen(killstreak).first();
        final Description description = leaderboard.getDescription(killstreak, first).join();
        assertEquals(List.of("Player", "Killstreak", "Rating", "Kills", "KDR", "Highest Killstreak", "Deaths"),
                List.copyOf(description.getProperties().keySet()));
        assertEquals(Component.text("9", NamedTextColor.GREEN),
                description.getProperties().get("Killstreak"));
        assertThrows(UnsupportedOperationException.class, () -> leaderboard.add(top, first.getValue()));
    }

    private PlayerMock player(String name) {
        final PlayerMock player = server.addPlayer(name);
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)",
                IDS.incrementAndGet(), player.getUniqueId().toString(), name);
        return player;
    }

    private UUID stats(int rating, int killstreak) {
        final UUID id = UUID.randomUUID();
        final long client = IDS.incrementAndGet();
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", client, id.toString(), "P" + client);
        database.getDslContext().execute("INSERT INTO combat_stats (client, realm, rating, killstreak, highest_killstreak) "
                + "VALUES (?, ?, ?, ?, ?)", client, REALM.getId(), rating, killstreak, killstreak);
        return id;
    }

    private static boolean hasStats(PlayerMock player) {
        return database.getDslContext().fetchOne("SELECT COUNT(*) FROM combat_stats AS cs INNER JOIN clients AS c ON cs.client = c.id "
                + "WHERE c.uuid = ?", player.getUniqueId().toString()).get(0, Long.class) == 1;
    }

    private static long count(String sql) {
        return database.getDslContext().fetchOne(sql).get(0, Long.class);
    }

    private static Contribution contribution(CombatData data, float share) {
        return new Contribution(IDS.incrementAndGet(), data.getHolder(), share * 20, share);
    }

    private static List<UUID> keys(Iterable<LeaderboardEntry<UUID, CombatData>> entries) {
        final List<UUID> keys = new ArrayList<>();
        entries.forEach(entry -> keys.add(entry.getKey()));
        return keys;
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
}
