package me.mykindos.betterpvp.champions.stats.repository;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A player's Champions stats per class: what is saved for each class, and what is read back for this realm. */
class ChampionsStatsRepositoryTest {

    private static final UUID ALICE = UUID.randomUUID();
    private static final UUID BOB = UUID.randomUUID();
    /** Another realm, such as a past season of this server. Kills only name their realm. */
    private static final int OTHER_REALM = 2;

    private PluginHarness<Champions, ChampionsComponent> harness;
    private ChampionsStatsRepository repository;
    private RoleManager roles;
    private DSLContext sql;
    private long nextId = 1_000;

    @BeforeEach
    void setUp() {
        harness = ChampionsHarness.boot();
        roles = mock(RoleManager.class);
        repository = new ChampionsStatsRepository(harness.getPlugin(), harness.getDatabase(), roles,
                mock(GlobalCombatStatsRepository.class));
        sql = harness.getDatabase().getDslContext();
        sql.execute("INSERT INTO clients (id, uuid, name) VALUES (100, ?, 'Alice'), (101, ?, 'Bob')",
                ALICE.toString(), BOB.toString());
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aClassIsReadBackWithItsRatingAndTheKillsAndDeathsPlayedAsIt() {
        stats(100, 1, "KNIGHT", 1_620, 0, 0);
        kill(1, 100, 101, "KNIGHT", "MAGE");
        kill(1, 100, 101, "KNIGHT", "MAGE");
        kill(1, 101, 100, "MAGE", "KNIGHT");
        kill(1, 100, 101, "ASSASSIN", "MAGE");

        final ChampionsCombatData knight = fetch(ALICE).getCombatData(Role.KNIGHT);

        assertEquals(1_620, knight.getRating());
        assertEquals(2, knight.getKills());
        assertEquals(1, knight.getDeaths());
    }

    @Test
    void anotherSeasonsKillsDoNotCount() {
        stats(100, 1, "KNIGHT", 1_500, 0, 0);
        kill(OTHER_REALM, 100, 101, "KNIGHT", "MAGE");

        assertEquals(0, fetch(ALICE).getCombatData(Role.KNIGHT).getKills());
    }

    @Disabled("CLANS-249 The key the save's upsert needs is added by a migration Flyway never runs")
    @Test
    void savingAClassWritesItsRatingAndKillstreaksOnce() {
        final ChampionsCombatData knight = new ChampionsCombatData(ALICE, roles, Role.KNIGHT);
        knight.setRating(1_700);
        knight.setKillStreak(2);
        knight.setHighestKillStreak(4);

        knight.prepareUpdates(ALICE, harness.getDatabase()).join();
        knight.setRating(1_710);
        knight.prepareUpdates(ALICE, harness.getDatabase()).join();

        final var rows = sql.fetch("SELECT rating, killstreak, highest_killstreak FROM champions_combat_stats"
                + " WHERE client = 100 AND realm = 1 AND class = 'KNIGHT'");
        assertEquals(1, rows.size());
        assertEquals(1_710, rows.getFirst().get(0, Integer.class));
        assertEquals(2, rows.getFirst().get(1, Integer.class));
        assertEquals(4, rows.getFirst().get(2, Integer.class));
    }

    @Test
    void invalidatedStatsAreNotReadBack() {
        stats(100, 1, "KNIGHT", 1_900, 0, 0);
        final Client alice = mock(Client.class);
        when(alice.getId()).thenReturn(100L);

        repository.validate(alice, false);
        harness.await(() -> sql.fetchCount(sql.selectFrom("champions_combat_stats").where("valid = false")) == 1);

        assertEquals(1_500, fetch(ALICE).getCombatData(Role.KNIGHT).getRating(), "back to the starting rating");
    }

    @Disabled("CLANS-250 fetchDataAsync sets each killstreak to itself instead of the stored value")
    @Test
    void aClassIsReadBackWithItsKillstreaks() {
        stats(100, 1, "KNIGHT", 1_500, 3, 7);

        final ChampionsCombatData knight = fetch(ALICE).getCombatData(Role.KNIGHT);

        assertEquals(3, knight.getKillStreak());
        assertEquals(7, knight.getHighestKillStreak());
    }

    @Disabled("CLANS-251 get_champions_data counts assists from every realm, while kills and deaths are this realm's")
    @Test
    void anotherSeasonsAssistsDoNotCount() {
        stats(100, 1, "KNIGHT", 1_500, 0, 0);
        final long killId = kill(OTHER_REALM, 101, 100, "MAGE", "MAGE");
        final long contributionId = nextId++;
        sql.execute("INSERT INTO kill_contributions (id, kill_id, contributor, contribution, damage) VALUES (?, ?, 100, 0.5, 5)",
                contributionId, killId);
        sql.execute("INSERT INTO champions_kill_contributions (contribution_id, contributor_class) VALUES (?, 'KNIGHT')",
                contributionId);

        assertEquals(0, fetch(ALICE).getCombatData(Role.KNIGHT).getAssists());
    }

    private RoleStatistics fetch(UUID player) {
        return repository.fetchDataAsync(player).join();
    }

    private void stats(long client, int realm, String role, int rating, int killstreak, int highest) {
        sql.execute("INSERT INTO champions_combat_stats (client, realm, class, rating, killstreak, highest_killstreak)"
                + " VALUES (?, ?, ?, ?, ?, ?)", client, realm, role, rating, killstreak, highest);
    }

    private long kill(int realm, long killer, long victim, String killerRole, String victimRole) {
        final long id = nextId++;
        sql.execute("INSERT INTO kills (id, realm, killer, victim, contribution, damage, rating_delta, time)"
                + " VALUES (?, ?, ?, ?, 1, 10, 15, 0)", id, realm, killer, victim);
        sql.execute("INSERT INTO champions_kills (kill_id, killer_class, victim_class) VALUES (?, ?, ?)",
                id, killerRole, victimRole);
        return id;
    }
}
