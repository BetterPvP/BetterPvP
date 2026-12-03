package me.mykindos.betterpvp.clans.service;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Runs the realm uniqueness migration over a database that already holds the duplicates it has to resolve. */
@Testcontainers
class RealmUniquenessMigrationTest {

    private static final Path MIGRATIONS = Path.of(System.getProperty("repo.root"), "plugins/clans/src/main/resources/clans-migrations/postgres");

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @Test
    void duplicatesKeepTheOldestRowAndTheRestAreRecorded() throws Exception {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword()); Statement statement = connection.createStatement()) {
            // The tables as they were before this migration
            statement.execute("DROP TABLE IF EXISTS clan_dropped_duplicates, clan_members, clan_territory, clans CASCADE");
            for (String table : tablesBefore()) {
                statement.execute(table);
            }
            statement.execute("INSERT INTO clans (id, realm, name) VALUES (1, 1, 'Alpha'), (2, 1, 'Bravo'), "
                    + "(3, 2, 'Charlie')");
            // Clans 1 and 2 both hold world/0/0 and both have player p in realm 1. Clan 3 is in another realm.
            statement.execute("INSERT INTO clan_territory (clan, chunk) VALUES (1, 'world/0/0'), (2, 'world/0/0'), "
                    + "(2, 'world/1/0'), (3, 'world/0/0')");
            statement.execute("INSERT INTO clan_members (clan, member, rank) VALUES (2, 'p', 'MEMBER'), "
                    + "(1, 'p', 'LEADER'), (1, 'q', 'MEMBER'), (3, 'p', 'LEADER')");

            statement.execute(Files.readString(MIGRATIONS.resolve("V20261130_1__Clan_realm_uniqueness.sql")));

            // Each row takes its own clan's realm
            assertEquals("1,1,2", column(statement,
                    "SELECT realm FROM clan_territory ORDER BY clan, chunk"));
            // The row written first stays: clan 1's claim, and clan 2's membership of p
            assertEquals("1:world/0/0,2:world/1/0,3:world/0/0", column(statement,
                    "SELECT clan || ':' || chunk FROM clan_territory ORDER BY clan, chunk"));
            assertEquals("1:q,2:p,3:p", column(statement,
                    "SELECT clan || ':' || member FROM clan_members ORDER BY clan, member"));
            assertEquals("clan_members:1:p:kept 2,clan_territory:2:world/0/0:kept 1", column(statement,
                    "SELECT source || ':' || clan || ':' || value || ':kept ' || kept_clan FROM clan_dropped_duplicates "
                            + "ORDER BY source"));

            assertThrows(SQLException.class, () -> statement.execute(
                    "INSERT INTO clan_territory (clan, chunk, realm) VALUES (2, 'world/0/0', 1)"));
            assertThrows(SQLException.class, () -> statement.execute(
                    "INSERT INTO clan_members (clan, member, rank, realm) VALUES (1, 'p', 'MEMBER', 1)"));
        }
    }

    @Test
    void aDatabaseWithoutDuplicatesLosesNothing() throws Exception {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword()); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS clan_dropped_duplicates, clan_members, clan_territory, clans CASCADE");
            for (String table : tablesBefore()) {
                statement.execute(table);
            }
            statement.execute("INSERT INTO clans (id, realm, name) VALUES (1, 1, 'Alpha')");
            statement.execute("INSERT INTO clan_territory (clan, chunk) VALUES (1, 'world/0/0')");
            statement.execute("INSERT INTO clan_members (clan, member, rank) VALUES (1, 'p', 'LEADER')");

            statement.execute(Files.readString(MIGRATIONS.resolve("V20261130_1__Clan_realm_uniqueness.sql")));

            assertEquals("1", column(statement, "SELECT COUNT(*) FROM clan_territory"));
            assertEquals("1", column(statement, "SELECT COUNT(*) FROM clan_members"));
            assertEquals("0", column(statement, "SELECT COUNT(*) FROM clan_dropped_duplicates"));
        }
    }

    private static String column(Statement statement, String sql) throws SQLException {
        final List<String> values = new ArrayList<>();
        try (ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                values.add(result.getString(1));
            }
        }
        return String.join(",", values);
    }

    /** The clan, territory and member tables as the first clans migration creates them. */
    private static List<String> tablesBefore() throws Exception {
        final Pattern create = Pattern.compile("CREATE TABLE IF NOT EXISTS (\\w+)\\s*\\(.*?\\);", Pattern.DOTALL);
        final Matcher matcher = create.matcher(Files.readString(MIGRATIONS.resolve("V20251005_1__Move_clans_to_global.sql")));
        final List<String> tables = new ArrayList<>();
        while (matcher.find()) {
            if (Set.of("clans", "clan_territory", "clan_members").contains(matcher.group(1))) {
                tables.add(matcher.group());
            }
        }
        return tables;
    }
}
