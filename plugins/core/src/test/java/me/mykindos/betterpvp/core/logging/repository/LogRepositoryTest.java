package me.mykindos.betterpvp.core.logging.repository;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS_CONTEXT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * Logs are looked up by one piece of their context, newest first, with all their context attached, and can be
 * narrowed to actions starting with a prefix. Only this realm's logs come back. Logs with no action are purged once
 * they are a week old, and every other log is kept.
 */
class LogRepositoryTest {

    private static final AtomicLong IDS = new AtomicLong(1000);
    private static final long NOW = System.currentTimeMillis();
    private static final long TWO_WEEKS_AGO = NOW - Duration.ofDays(14).toMillis();
    private static Database database;
    private static Realm originalRealm;
    private static LogRepository repository;
    private static long staleChatter;
    private static long staleJoin;
    private static long freshChatter;
    private static long elsewhereChatter;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "logs");
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(3, new Server(1, "here"), new Season(1, "test", LocalDate.now())));

        staleChatter = insert(3, "", "old chatter", TWO_WEEKS_AGO, Map.of("purge", "check"));
        staleJoin = insert(3, "CLAN_JOIN", "old join", TWO_WEEKS_AGO, Map.of("purge", "check"));
        freshChatter = insert(3, "", "new chatter", NOW, Map.of("purge", "check"));
        elsewhereChatter = insert(4, "", "another realm", TWO_WEEKS_AGO, Map.of("purge", "check"));

        // A disabled core runs the purge timer's first pass inline, so the week-old logs go here
        try (MockedStatic<JavaPlugin> plugin = mockStatic(JavaPlugin.class)) {
            plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
            repository = new LogRepository(database, mock(Core.class));
        }
    }

    @AfterAll
    static void tearDown() {
        Core.setCurrentRealm(originalRealm);
    }

    @Test
    void aWeekOldLogWithNoActionIsPurgedAndEveryOtherKept() {
        final Set<Long> left = database.getDslContext().select(LOGS.ID).from(LOGS)
                .where(LOGS.ID.in(staleChatter, staleJoin, freshChatter, elsewhereChatter))
                .fetchSet(LOGS.ID);

        assertEquals(Set.of(staleJoin, freshChatter, elsewhereChatter), left);
    }

    @Test
    void logsAreFoundByTheirContextNewestFirstWithAllTheirContext() {
        insert(3, "CLAN_JOIN", "alice joined", NOW - 2000, Map.of("clan", "11", "client", "alice"));
        insert(3, "CLAN_KICK", "bob was kicked", NOW - 1000, Map.of("clan", "11", "target_client", "bob"));
        insert(3, "CLAN_JOIN", "carol joined", NOW, Map.of("clan", "12", "client", "carol"));
        insert(4, "CLAN_JOIN", "someone elsewhere", NOW, Map.of("clan", "11"));

        final List<CachedLog> logs = repository.getLogsWithContext("clan", "11");

        assertEquals(List.of("bob was kicked", "alice joined"), logs.stream().map(CachedLog::getMessage).toList());
        final CachedLog kick = logs.getFirst();
        assertEquals("CLAN_KICK", kick.getAction());
        assertEquals(NOW - 1000, kick.getTimestamp());
        assertEquals(Map.of("clan", "11", "target_client", "bob"), kick.getContext());
    }

    @Test
    void logsCanBeNarrowedToActionsStartingWithAPrefix() {
        insert(3, "ITEM_PICKUP", "picked up", NOW - 2000, Map.of("item", "sword-1"));
        insert(3, "ITEM_DROP", "dropped", NOW - 1000, Map.of("item", "sword-1"));
        insert(3, "CLAN_JOIN", "unrelated", NOW, Map.of("item", "sword-1"));

        assertEquals(Set.of("picked up", "dropped"), messages(repository.getLogsWithContextAndAction("item",
                "sword-1", "ITEM_")));
        assertEquals(Set.of("dropped"), messages(repository.getLogsWithContextAndAction("item", "sword-1",
                "ITEM_DROP")));
        assertEquals(List.of(), repository.getLogsWithContext("item", "nothing-like-it"));
    }

    @Test
    @Disabled("CLANS-290: one log with an empty context value empties every lookup that finds it")
    void aLogWithAnEmptyContextValueDoesNotHideTheOthers() {
        insert(3, "CLAN_JOIN", "dave joined", NOW - 1000, Map.of("clan", "21", "client", "dave"));
        insert(3, "CLAN_LEAVE", "someone left", NOW, Map.of("clan", "21", "client_name", ""));

        assertEquals(Set.of("dave joined", "someone left"), messages(repository.getLogsWithContext("clan", "21")));
    }

    private static Set<String> messages(List<CachedLog> logs) {
        return logs.stream().map(CachedLog::getMessage).collect(Collectors.toSet());
    }

    private static long insert(int realm, String action, String message, long time, Map<String, String> context) {
        final long id = IDS.incrementAndGet();
        database.getDslContext().insertInto(LOGS)
                .set(LOGS.ID, id)
                .set(LOGS.REALM, realm)
                .set(LOGS.LEVEL, "INFO")
                .set(LOGS.ACTION, action)
                .set(LOGS.MESSAGE, message)
                .set(LOGS.LOG_TIME, time)
                .execute();
        context.forEach((key, value) -> database.getDslContext().insertInto(LOGS_CONTEXT)
                .set(LOGS_CONTEXT.LOG_ID, id)
                .set(LOGS_CONTEXT.REALM, realm)
                .set(LOGS_CONTEXT.CONTEXT, key)
                .set(LOGS_CONTEXT.VALUE, value)
                .execute());
        return id;
    }
}
