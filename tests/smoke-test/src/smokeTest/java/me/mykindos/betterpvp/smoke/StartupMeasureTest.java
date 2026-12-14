package me.mykindos.betterpvp.smoke;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** How {@link StartupTest} counts the lines of a server log. Needs no server. */
class StartupMeasureTest {

    @Test
    void aReadOfATableThatIsNotMigratedYetIsCounted() {
        final Map<String, Integer> counts = StartupTest.measure(List.of(
                "[Clans] Failed to load dominance scale",
                "org.postgresql.util.PSQLException: ERROR: relation \"public.clans_dominance_scale\" does not exist",
                "[Core] Startup summary: items=1"));

        assertEquals(1, counts.get("errors.missing_table"));
        assertEquals(1, counts.get("items"));
    }

    @Test
    void aCleanLogCountsNoMissingTables() {
        assertEquals(0, StartupTest.measure(List.of("[Clans] Loaded 12 dominance scale entries"))
                .get("errors.missing_table"));
    }
}
