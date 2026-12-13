package me.mykindos.betterpvp.core.logging.appenders;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.jooq.tables.records.LogsContextRecord;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.logging.PendingLog;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.jooq.Record;
import org.jooq.Result;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.LOGS_CONTEXT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Logs with context are held and written to the database together in one batch, each with its context, under this
 * server's realm. Logs with no context, errors and debug lines stay out, a thrown exception's trace is kept with its
 * message, and a message too long for the column is cut short.
 */
class DatabaseAppenderTest {

    private static final AtomicLong IDS = new AtomicLong();
    private static Database database;
    private Realm originalRealm;
    private DatabaseAppender appender;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "logs");
    }

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(3, new Server(1, "here"), new Season(1, "test", LocalDate.now())));
        database.getDslContext().deleteFrom(LOGS).execute();
        // A disabled core runs the batch timer's first pass inline, with nothing to write yet
        appender = new DatabaseAppender(database, mock(Core.class));
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
    }

    @Test
    void logsWithContextAreWrittenTogetherWithTheirContext() throws Exception {
        final PendingLog join = log("INFO", "joined the clan").setAction("CLAN_JOIN").addContext("clan", "7")
                .addContext("client", "alice");
        final PendingLog leave = log("WARN", null).addContext("clan", "7");

        appender.append(join);
        appender.append(leave);
        assertTrue(rows().isEmpty(), "nothing is written until the batch runs");
        flush();

        final Result<Record> rows = rows();
        assertEquals(2, rows.size());
        final Record written = rows.stream().filter(row -> row.get(LOGS.ID) == join.getId()).findFirst().orElseThrow();
        assertEquals("INFO", written.get(LOGS.LEVEL));
        assertEquals("CLAN_JOIN", written.get(LOGS.ACTION));
        assertEquals("joined the clan", written.get(LOGS.MESSAGE));
        assertEquals(join.getTime(), written.get(LOGS.LOG_TIME));
        assertEquals(3, written.get(LOGS.REALM));
        assertEquals(Map.of("clan", "7", "client", "alice"), context(join.getId()));
        final Record unnamed = rows.stream().filter(row -> row.get(LOGS.ID) == leave.getId()).findFirst()
                .orElseThrow();
        assertEquals("", unnamed.get(LOGS.ACTION));
        assertEquals("", unnamed.get(LOGS.MESSAGE));
    }

    @Test
    void logsWithoutContextErrorsAndDebugLinesStayOut() throws Exception {
        appender.append(null);
        appender.append(log("INFO", "no context"));
        appender.append(log("ERROR", "broke").addContext("clan", "7"));
        appender.append(log("debug", "noise").addContext("clan", "7"));
        flush();

        assertEquals(0, rows().size(), "none of these logs is written");
    }

    @Test
    void aThrownExceptionKeepsItsTraceWithTheMessage() throws Exception {
        final PendingLog failed = new PendingLog(IDS.incrementAndGet(), "Test", "WARN", "could not pay",
                System.currentTimeMillis(), new Object[]{"not a throwable", new IllegalStateException("no funds")})
                .addContext("client", "alice");

        appender.append(failed);
        flush();

        final String message = rows().getFirst().get(LOGS.MESSAGE);
        assertTrue(message.startsWith("could not pay\njava.lang.IllegalStateException: no funds"), message);
    }

    @Test
    void aMessageTooLongForTheColumnIsCutShort() throws Exception {
        appender.append(log("INFO", "x".repeat(70_000)).addContext("clan", "7"));
        flush();

        final String message = rows().getFirst().get(LOGS.MESSAGE);
        assertEquals(65_535, message.length());
        assertTrue(message.endsWith("x..."));
    }

    @Test
    void aBatchThatCannotBeWrittenIsDroppedWithoutStoppingTheNext() throws Exception {
        final PendingLog first = log("INFO", "first").addContext("clan", "7");
        appender.append(first);
        flush();

        // The same id again breaks the batch's primary key, so the whole batch is rolled back
        final PendingLog clash = new PendingLog(first.getId(), "Test", "INFO", "again", 0, null)
                .addContext("clan", "7");
        final PendingLog alongside = log("INFO", "alongside").addContext("clan", "7");
        appender.append(clash);
        appender.append(alongside);
        flush();
        final PendingLog later = log("INFO", "later").addContext("clan", "7");
        appender.append(later);
        flush();

        assertEquals("first,later", rows().stream().map(row -> row.get(LOGS.MESSAGE)).sorted()
                .collect(Collectors.joining(",")));
    }

    private static PendingLog log(String level, String message) {
        return new PendingLog(IDS.incrementAndGet(), "Test", level, message, System.currentTimeMillis(), null);
    }

    private static Result<Record> rows() {
        return database.getDslContext().select().from(LOGS).fetch();
    }

    private static Map<String, String> context(long id) {
        return database.getDslContext().selectFrom(LOGS_CONTEXT).where(LOGS_CONTEXT.LOG_ID.eq(id)).fetch().stream()
                .collect(Collectors.toMap(LogsContextRecord::getContext, LogsContextRecord::getValue));
    }

    // The batch normally runs on a timer and writes on a single background thread, so a test runs it at once and
    // waits for that thread to finish
    private void flush() throws ReflectiveOperationException {
        final Method process = DatabaseAppender.class.getDeclaredMethod("processBatchedLogs");
        process.setAccessible(true);
        process.invoke(appender);
        final Field executor = DatabaseAppender.class.getDeclaredField("LOG_EXECUTOR");
        executor.setAccessible(true);
        CompletableFuture.runAsync(() -> { }, (Executor) executor.get(null)).join();
    }
}
