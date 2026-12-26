package me.mykindos.betterpvp.core.framework.economy.ledger;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Every entry of a posting is written with the posting's reference, and a failed write never reaches the caller. */
class DatabaseLedgerJournalTest {

    private static EmbeddedPostgres postgres;

    @BeforeAll
    static void startPostgres() throws Exception {
        postgres = TestPostgres.start(EmbeddedPostgres.builder());
        try (Connection connection = postgres.getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(migration("V20261127_1__Create_ledger_entries.sql"));
            statement.execute(migration("V20261207_331__Add_item_to_ledger_entries.sql"));
        }
    }

    private static String migration(String name) throws Exception {
        return new String(DatabaseLedgerJournalTest.class.getClassLoader()
                .getResourceAsStream("core-migrations/postgres/ledger/" + name).readAllBytes(), StandardCharsets.UTF_8);
    }

    @AfterAll
    static void stopPostgres() throws Exception {
        postgres.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        try (Connection connection = postgres.getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE ledger_entries");
        }
    }

    @Test
    void everyEntryIsWrittenWithThePostingsReference() throws Exception {
        final LedgerPosting posting = new LedgerPosting(List.of(
                new LedgerEntry("player:a", LedgerAccounts.AUCTION_HOUSE, 500, "auction.buy"),
                new LedgerEntry(LedgerAccounts.AUCTION_HOUSE, "player:b", 475, "auction.proceeds")), "auction:9");

        journalOn(postgres.getPostgresDatabase()).record(posting);

        assertEquals(List.of("player:a>system:auction-house:500:auction.buy:auction:9",
                "system:auction-house>player:b:475:auction.proceeds:auction:9"), rows());
    }

    @Test
    void aPostingWithoutAReferenceIsWrittenWithout() throws Exception {
        journalOn(postgres.getPostgresDatabase()).record(LedgerPosting.of(
                new LedgerEntry(LedgerAccounts.SHOP, "player:a", 5, "shop.sell")));

        assertEquals(List.of("system:shop>player:a:5:shop.sell:null"), rows());
    }

    @Test
    void anEntryThatPaidForItemsIsWrittenWithTheItemAndQuantity() throws Exception {
        journalOn(postgres.getPostgresDatabase()).record(LedgerPosting.of(
                new LedgerEntry("player:a", LedgerAccounts.SHOP, 30, "shop.buy", "minecraft:cobblestone", 3)));
        journalOn(postgres.getPostgresDatabase()).record(LedgerPosting.of(
                new LedgerEntry(LedgerAccounts.SHOP, "player:a", 5, "coin.pickup")));

        assertEquals(List.of("shop.buy:minecraft:cobblestone:3", "coin.pickup:null:null"), items());
    }

    @Test
    void aWriteThatFailsIsLoggedNotThrown() {
        final DataSource broken = mock(DataSource.class);

        assertDoesNotThrow(() -> journalOn(broken).record(LedgerPosting.of(
                new LedgerEntry(LedgerAccounts.SHOP, "player:a", 5, "shop.sell"))));
    }

    private static DatabaseLedgerJournal journalOn(DataSource dataSource) {
        final IDatabaseConnection connection = mock(IDatabaseConnection.class);
        when(connection.getDataSource()).thenReturn(dataSource);
        final Database database = mock(Database.class);
        when(database.getAsyncDslContext()).thenReturn(new AsyncDSLContext(connection, Runnable::run));
        return new DatabaseLedgerJournal(database);
    }

    private static List<String> rows() throws Exception {
        final List<String> rows = new ArrayList<>();
        try (Connection connection = postgres.getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT from_account, to_account, amount, reason, reference FROM ledger_entries ORDER BY id")) {
            while (result.next()) {
                rows.add(result.getString(1) + ">" + result.getString(2) + ":" + result.getLong(3) + ":"
                        + result.getString(4) + ":" + result.getString(5));
            }
        }
        return rows;
    }

    private static List<String> items() throws Exception {
        final List<String> rows = new ArrayList<>();
        try (Connection connection = postgres.getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT reason, item, quantity FROM ledger_entries ORDER BY id")) {
            while (result.next()) {
                rows.add(result.getString(1) + ":" + result.getString(2) + ":" + result.getString(3));
            }
        }
        return rows;
    }

}
