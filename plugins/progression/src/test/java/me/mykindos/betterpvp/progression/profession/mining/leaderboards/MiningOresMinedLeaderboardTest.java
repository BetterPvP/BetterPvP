package me.mykindos.betterpvp.progression.profession.mining.leaderboards;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.stats.LeaderboardCategory;
import me.mykindos.betterpvp.core.stats.SearchOptions;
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
        assertTrue(leaderboard.getSorter(SearchOptions.EMPTY).compare(20, 10) < 0, "more ores sorts first");
        assertEquals(5, leaderboard.join(2, 3));
    }

    @Test
    void aPlayerWithNoRecordThisSeasonHasMinedNothing() {
        assertEquals(0, leaderboard.fetch(SearchOptions.EMPTY, harness.getDatabase(), UUID.randomUUID()));
    }

    @Test
    void theTopTenIsEmptyBeforeAnyoneHasMined() {
        assertTrue(leaderboard.fetchAll(SearchOptions.EMPTY, harness.getDatabase()).isEmpty());
    }

}
