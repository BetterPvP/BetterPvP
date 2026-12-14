package me.mykindos.betterpvp.progression.profession.mining.leaderboards;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;
import me.mykindos.betterpvp.core.stats.SearchOptions;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profession.mining.MiningFeature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Total Ores Mined leaderboard reads the season's mining records, most ores first. */
class MiningOresMinedLeaderboardTest {

    /** The board's totals are read for a window, and this season's is the widest. */
    private static final SearchOptions SEASON = SearchOptions.builder().sort(TemporalSort.SEASONAL).build();

    private PluginHarness<Progression, ProgressionComponent> harness;
    private MiningOresMinedLeaderboard leaderboard;

    @BeforeEach
    void setUp() {
        harness = ProgressionHarness.boot(MiningFeature.class);
        leaderboard = new MiningOresMinedLeaderboard(harness.getDatabase(), harness.getServices().leaderboardSync(),
                harness.getClientManager(), harness.getComponent().miningHandler());
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void itIsAProfessionLeaderboardSortedMostOresFirst() {
        assertEquals("Total Ores Mined", leaderboard.getName());
        assertEquals(LeaderboardCategory.PROFESSION, leaderboard.getCategory());
        assertTrue(leaderboard.getSorter(SearchOptions.EMPTY).compare(20L, 10L) < 0, "more ores sorts first");
        assertEquals(5L, leaderboard.join(2L, 3L));
    }

    @Test
    void aPlayerWithNoRecordThisSeasonHasMinedNothing() {
        assertEquals(0, leaderboard.fetch(SEASON, harness.getDatabase(), UUID.randomUUID()));
    }

    @Test
    void theTopTenIsEmptyBeforeAnyoneHasMined() {
        assertTrue(leaderboard.fetchAll(SEASON, harness.getDatabase()).isEmpty());
    }

}
