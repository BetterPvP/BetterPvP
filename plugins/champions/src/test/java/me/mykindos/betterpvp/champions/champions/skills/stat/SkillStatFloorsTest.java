package me.mykindos.betterpvp.champions.champions.skills.stat;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Skill stat floors")
class SkillStatFloorsTest {

    private static final double DELTA = 1e-9;

    private final SkillStatFloors floors = SkillStatFloors.defaults();

    @Test
    @DisplayName("keeps a modified value at or above the floor")
    void floorsAModifiedValue() {
        assertEquals(0.1, floors.apply(SkillStat.COOLDOWN, 5, -2), DELTA);
        assertEquals(3, floors.apply(SkillStat.COOLDOWN, 5, 3), DELTA);
    }

    @Test
    @DisplayName("uses the skill's own value as the floor when it is already below the floor")
    void skillBelowTheFloor() {
        assertEquals(0, floors.apply(SkillStat.RADIUS, 0, -1), DELTA);
        assertEquals(0.3, floors.apply(SkillStat.RADIUS, 0.3, 0.2), DELTA);
        assertEquals(0.4, floors.apply(SkillStat.RADIUS, 0.3, 0.4), DELTA);
    }

    @Test
    @DisplayName("rounds counts down to a whole number")
    void countsRoundDown() {
        assertEquals(3, floors.apply(SkillStat.PROJECTILE_COUNT, 3, 3.9), DELTA);
        assertEquals(0, floors.apply(SkillStat.TARGET_COUNT, 2, -4), DELTA);
    }

    @Test
    @DisplayName("reads each floor from config and writes the defaults it is missing")
    void readsConfig() {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("augments.floors.cooldown", 0.5);

        final SkillStatFloors read = SkillStatFloors.read(config);

        assertEquals(0.5, read.getFloor(SkillStat.COOLDOWN), DELTA);
        assertEquals(0.5, read.getFloor(SkillStat.RADIUS), DELTA);
        assertEquals(0.0, config.getDouble("augments.floors.energy", -1), DELTA);
    }

}
