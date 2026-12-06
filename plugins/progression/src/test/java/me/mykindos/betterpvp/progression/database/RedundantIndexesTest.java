package me.mykindos.betterpvp.progression.database;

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
 * CLANS-312: after Progression's migrations each redundant index is gone, and the index that answers its lookups is still
 * there. CLANS-325 replaced progression_mining, whose primary key covered its duplicate, with progression_mining_daily.
 */
class RedundantIndexesTest {

    private static Database database;
    private static Set<String> indexes;

    @BeforeAll
    static void start() {
        database = TestPostgres.create("classpath:progression-migrations/postgres/", "progression");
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
            "idx_progression_mining_client_season_material, progression_mining_daily_pkey",
            "idx_progression_mining_season_material, idx_progression_mining_daily_season_day",
    })
    void redundantIndexIsDropped(String dropped, String coveredBy) {
        assertFalse(indexes.contains(dropped), dropped + " should be dropped");
        assertTrue(indexes.contains(coveredBy), coveredBy + " should still exist");
    }
}
