package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.logging.KillClanLog;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The clan kill log reads from get_clan_kill_logs as the migrations build it: a clan's kills, newest first, with the
 * names of both players and both clans.
 */
class ClanKillLogsTest {

    private PluginHarness<Clans, CoreServices> harness;
    private Database database;
    private ClanHistoryStore history;
    private ClanManager clanManager;
    private Clan wolves;
    private Clan bears;
    private Clan foxes;

    @BeforeEach
    void setUp() {
        // Clans registers these as it loads, and the registry outlives each test's server
        LootEntryRegistry.unregister("given_clan_energy");
        LootEntryRegistry.unregister("dropped_clan_energy");
        harness = PluginHarness.of(Clans.class)
                .migrations("classpath:clans-migrations/postgres/", "clans")
                .boot((plugin, core) -> core, core -> Map.of());
        database = harness.getDatabase();
        history = new ClanHistoryStore(database, mock(LogRepository.class));

        final ClanRepository repository = RepositoryFixtures.clanRepository(database, new PropertyMapper(database));
        wolves = clan(repository, 1, "Wolves");
        bears = clan(repository, 2, "Bears");
        foxes = clan(repository, 3, "Foxes");
        clanManager = mock(ClanManager.class);
        when(clanManager.getClanById(anyLong())).thenReturn(Optional.empty());
        for (Clan clan : List.of(wolves, bears, foxes)) {
            when(clanManager.getClanById(clan.getId())).thenReturn(Optional.of(clan));
        }

        client(101, "Alpha");
        client(102, "Bruin");
        client(103, "Reynard");
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aClansKillsComeBackNewestFirstWithPlayerAndClanNames() {
        kill(1, 101, 102, 1_000, wolves, bears, 2.5);
        kill(2, 102, 101, 3_000, bears, wolves, 1.0);
        kill(3, 103, 102, 2_000, foxes, bears, 4.0);
        // A clan's own member killed by a clanless player still shows, with no clan on that side
        kill(4, 103, 101, 4_000, null, wolves, 0.0);

        final List<KillClanLog> logs = history.getClanKillLogs(wolves, clanManager).join();

        assertEquals(List.of(
                "Reynard () killed Alpha (Wolves) at 4000 for 0.0",
                "Bruin (Bears) killed Alpha (Wolves) at 3000 for 1.0",
                "Alpha (Wolves) killed Bruin (Bears) at 1000 for 2.5"
        ), describe(logs));
    }

    @Test
    void aKillWithinOneClanIsListedOnce() {
        kill(1, 101, 102, 1_000, wolves, wolves, 0.0);

        assertEquals(List.of("Alpha (Wolves) killed Bruin (Wolves) at 1000 for 0.0"),
                describe(history.getClanKillLogs(wolves, clanManager).join()));
    }

    @Test
    void aClanWithNoKillsHasAnEmptyLog() {
        kill(1, 101, 102, 1_000, wolves, bears, 1.0);

        assertEquals(List.of(), history.getClanKillLogs(foxes, clanManager).join());
    }

    private static Clan clan(ClanRepository repository, long id, String name) {
        final Clan clan = new Clan(id);
        clan.setName(name);
        repository.save(clan);
        return clan;
    }

    private void client(long id, String name) {
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)",
                id, UUID.randomUUID().toString(), name);
    }

    private void kill(long id, long killer, long victim, long time, Clan killerClan, Clan victimClan, double dominance) {
        database.getDslContext().execute("INSERT INTO kills (id, realm, killer, victim, contribution, damage, rating_delta, time) "
                + "VALUES (?, 1, ?, ?, 1, 1, 0, ?)", id, killer, victim, time);
        history.addClanKill(id, killerClan, victimClan, dominance).join();
    }

    private static List<String> describe(List<KillClanLog> logs) {
        return logs.stream()
                .map(log -> log.getKillerName() + " (" + log.getKillerClanName() + ") killed "
                        + log.getVictimName() + " (" + log.getVictimClanName() + ") at " + log.getTime()
                        + " for " + log.getDominance())
                .toList();
    }

}
