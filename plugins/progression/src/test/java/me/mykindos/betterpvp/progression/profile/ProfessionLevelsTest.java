package me.mykindos.betterpvp.progression.profile;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Each profession level costs 10.4% more experience than the one before it, starting at 80 for level 2. */
class ProfessionLevelsTest {

    private final ProfessionData data = new ProfessionData(UUID.randomUUID(), "Mining");

    @Test
    void aNewPlayerIsLevelOne() {
        assertEquals(1, data.getLevelFromExperience(0));
        assertEquals(1, data.getLevelFromExperience(79.99));
    }

    @Test
    void eightyExperienceIsLevelTwo() {
        assertEquals(2, data.getLevelFromExperience(80));
    }

    @Test
    void eachLevelCostsTenPointFourPercentMoreThanTheLast() {
        // 80 for level 2, then 88.32 more for level 3, then 97.505 more for level 4
        assertEquals(2, data.getLevelFromExperience(168.31));
        assertEquals(3, data.getLevelFromExperience(168.33));
        assertEquals(3, data.getLevelFromExperience(265.82));
        assertEquals(4, data.getLevelFromExperience(265.83));
    }

    @Test
    void theExperienceForALevelIsWhereThatLevelStarts() {
        assertEquals(0, data.getExperienceForLevel(1));
        assertEquals(80, data.getExperienceForLevel(2), 1e-9);
        assertEquals(168.32, data.getExperienceForLevel(3), 1e-9);
        for (int level = 2; level <= 100; level++) {
            final double start = data.getExperienceForLevel(level);
            assertEquals(level, data.getLevelFromExperience(start + 1e-6), "start of level " + level);
            assertEquals(level - 1, data.getLevelFromExperience(start - 1e-6), "just below level " + level);
        }
    }

    @Test
    void grantingExperienceWithNoPlayerChangesNothing() {
        // The experience itself is added by the listener that handles the granted event
        data.grantExperience(500, null);

        assertEquals(0, data.getExperience());
    }
}
