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
    void duplicatesKeepTheLeaderOrTheOldestRowAndTheRestAreRecorded() throws Exception {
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
            // The claim written first stays, and p stays in the clan they lead
            assertEquals("1:world/0/0,2:world/1/0,3:world/0/0", column(statement,
                    "SELECT clan || ':' || chunk FROM clan_territory ORDER BY clan, chunk"));
            assertEquals("1:p,1:q,3:p", column(statement,
                    "SELECT clan || ':' || member FROM clan_members ORDER BY clan, member"));
            assertEquals("clan_members:2:p:kept 1,clan_territory:2:world/0/0:kept 1", column(statement,
                    "SELECT source || ':' || clan || ':' || value || ':kept ' || kept_clan FROM clan_dropped_duplicates "
                            + "ORDER BY source"));

            assertThrows(SQLException.class, () -> statement.execute(
                    "INSERT INTO clan_territory (clan, chunk, realm) VALUES (2, 'world/0/0', 1)"));
            assertThrows(SQLException.class, () -> statement.execute(
                    "INSERT INTO clan_members (clan, member, rank, realm) VALUES (1, 'p', 'MEMBER', 1)"));
        }
    }

    @Test
    void noClanIsLeftWithoutALeaderOrTheChunkItsCoreStandsIn() throws Exception {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword()); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS clan_dropped_duplicates, clan_members, clan_territory, clans CASCADE");
            for (String table : tablesBefore()) {
                statement.execute(table);
            }
            // Bravo's core stands in chunk (-1, 0), which Alpha claimed first. Charlie's is stored badly.
            // Delta had no leader before the migration, and loses no one to it
            statement.execute("INSERT INTO clans (id, realm, name, home) VALUES (1, 1, 'Alpha', NULL), "
                    + "(2, 1, 'Bravo', 'world, -3.5, 64.0, 7.5, 90.0, 0.0'), (3, 1, 'Charlie', 'nowhere'), "
                    + "(4, 1, 'Delta', NULL)");
            statement.execute("INSERT INTO clan_territory (clan, chunk) VALUES (1, 'world/ -1/ 0'), "
                    + "(2, 'world/ -1/ 0'), (3, 'world/ 5/ 5'), (1, 'world/ 5/ 5')");
            // p leads Alpha and Bravo. t is in Alpha first, but is all of Charlie and its leader.
            statement.execute("INSERT INTO clan_members (clan, member, rank) VALUES (1, 'p', 'LEADER'), "
                    + "(1, 'q', 'MEMBER'), (2, 's', 'MEMBER'), (2, 'r', 'ADMIN'), (2, 'p', 'LEADER'), "
                    + "(1, 't', 'RECRUIT'), (3, 't', 'LEADER'), (4, 'u', 'ADMIN')");

            statement.execute(Files.readString(MIGRATIONS.resolve("V20261130_1__Clan_realm_uniqueness.sql")));

            assertEquals("1:p:LEADER,1:q:MEMBER,2:r:LEADER,2:s:MEMBER,3:t:LEADER,4:u:ADMIN", column(statement,
                    "SELECT clan || ':' || member || ':' || rank FROM clan_members ORDER BY clan, member"));
            assertEquals("2:world/ -1/ 0,3:world/ 5/ 5", column(statement,
                    "SELECT clan || ':' || chunk FROM clan_territory ORDER BY clan, chunk"));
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
