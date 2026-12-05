package me.mykindos.betterpvp.champions.database;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CLANS-312: after Champions's migrations each redundant index is gone, and the index that answers its lookups is still
 * there.
 */
class RedundantIndexesTest {

    private static Database database;
    private static Set<String> indexes;

    @BeforeAll
    static void start() {
        database = TestPostgres.create("classpath:champions-migrations/postgres/", "champions");
        indexes = database.getDslContext().fetchValues("SELECT indexname FROM pg_indexes WHERE schemaname = 'public'")
                .stream().map(String::valueOf).collect(Collectors.toSet());
    }

    @AfterAll
    static void stop() {
        TestPostgres.close(database);
    }

    @DisplayName("A redundant index is dropped and the one covering it stays")
    @ParameterizedTest(name = "{0} is covered by {1}")
    @CsvSource({
            "idx_champions_combat_stats_realm_class_valid, idx_champions_combat_stats_realm_class_rating",
    })
    void redundantIndexIsDropped(String dropped, String coveredBy) {
        assertFalse(indexes.contains(dropped), dropped + " should be dropped");
        assertTrue(indexes.contains(coveredBy), coveredBy + " should still exist");
    }
}
