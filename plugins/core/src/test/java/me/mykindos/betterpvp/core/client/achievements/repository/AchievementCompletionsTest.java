package me.mykindos.betterpvp.core.client.achievements.repository;

import lombok.Value;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.general.damagedealt.DamageDealtAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.general.playerkills.PlayerKillsAchievement;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageStat;
import me.mykindos.betterpvp.core.client.stats.impl.utility.Relation;
import me.mykindos.betterpvp.core.client.stats.impl.utility.Type;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An achievement from the stat that moves it to its completion in the database: the manager finds the achievements a
 * stat change concerns, a player who reaches the goal completes it once with their place among everyone who has, and
 * the completion reads back for them.
 */
class AchievementCompletionsTest {

    private static final Realm REALM = new Realm(1, new Server(0, "Champions"), new Season(0, "Legacy", LocalDate.now()));
    private static final AtomicLong IDS = new AtomicLong(5_000);

    private static Database database;
    private static Realm realmBefore;
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private AchievementCompletionRepository repository;
    private AchievementManager manager;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "achievement_completions");
        database.getDslContext().execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 0)");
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
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        final ClientManager clients = mock(ClientManager.class);
        final ConstructorGraph graph = new ConstructorGraph(Map.of(Database.class, database, Core.class, core,
                ClientManager.class, clients));
        repository = graph.get(AchievementCompletionRepository.class);
        manager = graph.get(AchievementManager.class);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A change to a watched stat finds the achievement, and a damage stat finds no damage achievement (CLANS-253)")
    void theManagerFindsAchievementsByStat() {
        final PlayerKillsAchievement kills = registered(new PlayerKillsAchievement("kills_index", 5));
        final DamageDealtAchievement damage = registered(new DamageDealtAchievement("damage_index", 100));

        assertEquals(Set.of(kills), manager.getAchievementsForStat(ClientStat.PLAYER_KILLS));
        final DamageStat dealt = DamageStat.builder().relation(Relation.DEALT).type(Type.AMOUNT)
                .damageCause(mock(DamageCause.class)).build();
        assertTrue(manager.getAchievementsForStat(dealt).isEmpty(), damage.getName());
    }

    @Test
    @DisplayName("Registering an achievement twice, or completing one that was never registered, is refused")
    void bindingIsChecked() {
        final PlayerKillsAchievement achievement = registered(new PlayerKillsAchievement("kills_bind", 1));
        final PlayerKillsAchievement unregistered = new PlayerKillsAchievement("kills_unbound", 1);

        assertThrows(IllegalStateException.class, () -> achievement.bind(manager));
        assertThrows(IllegalStateException.class, () -> unregistered.complete(player("Loose").getContainer()));
    }

    @Test
    @DisplayName("A player reaching the goal completes it once, ranked by when they did, counted, and it reads back")
    void completionIsSavedRankedAndReadBack() {
        final PlayerKillsAchievement achievement = registered(new PlayerKillsAchievement("kills_complete", 2));
        final Player first = player("First");
        final Player second = player("Second");

        first.kills(1);
        achievement.forceCheck(first.getContainer());
        assertTrue(achievement.getAchievementCompletion(first.getContainer()).isEmpty());

        first.kills(1);
        achievement.forceCheck(first.getContainer());
        eventually(() -> assertTrue(achievement.getAchievementCompletion(first.getContainer()).isPresent()));
        achievement.forceCheck(first.getContainer());

        second.kills(3);
        achievement.forceCheck(second.getContainer());
        eventually(() -> assertTrue(achievement.getAchievementCompletion(second.getContainer()).isPresent()));

        // Completion times are kept to the second, so the first is moved a minute earlier to rank them apart
        database.getDslContext().execute("UPDATE achievement_completions SET timestamp = timestamp - interval '1 minute' "
                + "WHERE client = ?", first.getClient().getId());
        final AchievementCompletionsConcurrentHashMap reread = repository.loadForContainer(first.fresh()).join();
        final AchievementCompletion completion = reread.getCompletion(achievement, REALM.getSeason()).orElseThrow();
        assertEquals(0, completion.getCompletedRank());
        // Loading brings the rank; how many completed it is the manager's count, filled in for loaded clients
        assertEquals(0, completion.getTotalCompletions());
        assertSame(StatFilterType.SEASON, completion.getAchievementFilterType());
        final AchievementCompletion secondPlace = repository.loadForContainer(second.fresh()).join()
                .getCompletion(achievement, REALM.getSeason()).orElseThrow();
        assertEquals(1, secondPlace.getCompletedRank());
        assertEquals(2, manager.getTotalCompletion(achievement, REALM.getSeason()));
        assertTrue(achievement.getCompletionComponent(first.getContainer()).size() == 3);
    }

    @Test
    @DisplayName("Crossing a notify threshold tells the online player their progress, and settings come from the config")
    void progressIsAnnounced() {
        final PlayerKillsAchievement achievement = registered(new PlayerKillsAchievement("kills_progress", 10));
        achievement.loadConfig("", new ExtendedYamlConfiguration());
        final PlayerMock online = server.addPlayer("Online");
        final long id = IDS.incrementAndGet();
        final String uuid = online.getUniqueId().toString();
        final Player here = new Player(new Client(id, new Gamer(id, uuid), uuid, "Online", Rank.PLAYER));

        here.kills(6);
        // 40% to 60% crosses the 50% threshold. The whole stat-change path fires an async event, so this calls the
        // notify step it ends in directly, on the thread where Core's lookup is stubbed
        achievement.handleNotify(here.getContainer(), 0.4f, 0.6f);
        achievement.handleNotify(here.getContainer(), 0.6f, 0.7f);

        assertEquals(List.of("core.achievement.progress"), keys(online));
    }

    private <T extends IAchievement> T registered(T achievement) {
        achievement.loadConfig("", new ExtendedYamlConfiguration());
        manager.addObject(achievement.getNamespacedKey(), achievement, mock(BPvPPlugin.class));
        return achievement;
    }

    private Player player(String name) {
        final long id = IDS.incrementAndGet();
        final UUID uuid = UUID.randomUUID();
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid.toString(), name);
        return new Player(new Client(id, new Gamer(id, uuid.toString()), uuid.toString(), name, Rank.PLAYER));
    }

    private static void eventually(Runnable assertion) {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (true) {
            try {
                assertion.run();
                return;
            } catch (AssertionError | RuntimeException e) {
                if (System.currentTimeMillis() > deadline) {
                    throw e;
                }
                Thread.onSpinWait();
            }
        }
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

    /** A client with its stats, and a fresh copy of it as a later load would give. */
    @Value
    private static class Player {

        Client client;
        StatContainer container;

        Player(Client client) {
            this.client = client;
            this.container = client.getStatContainer();
        }

        void kills(long count) {
            container.getStats().increase(REALM, ClientStat.PLAYER_KILLS, count);
        }

        StatContainer fresh() {
            return new Client(client.getId(), new Gamer(client.getId(), client.getUuid()), client.getUuid(),
                    client.getName(), Rank.PLAYER).getStatContainer();
        }
    }
}
