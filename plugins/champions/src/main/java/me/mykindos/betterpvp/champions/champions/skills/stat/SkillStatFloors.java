package me.mykindos.betterpvp.champions.champions.skills.stat;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

import java.util.EnumMap;
import java.util.Map;

/**
 * The lowest value each {@link SkillStat} can be modified down to, from {@code augments.floors.<stat>} in the
 * Champions {@code config.yml}. A cooldown never reaches 0, and energy, damage and durations never go negative.
 */
public final class SkillStatFloors {

    private static final String PATH = "augments.floors.";

    private final Map<SkillStat, Double> floors = new EnumMap<>(SkillStat.class);

    /**
     * @param floors the floor of each stat, with any stat left out on its default floor
     */
    public SkillStatFloors(Map<SkillStat, Double> floors) {
        for (SkillStat stat : SkillStat.values()) {
            this.floors.put(stat, floors.getOrDefault(stat, stat.getDefaultFloor()));
        }
    }

    /**
     * @return every stat on its default floor
     */
    public static SkillStatFloors defaults() {
        return new SkillStatFloors(Map.of());
    }

    public static SkillStatFloors read(ExtendedYamlConfiguration config) {
        final Map<SkillStat, Double> floors = new EnumMap<>(SkillStat.class);
        for (SkillStat stat : SkillStat.values()) {
            floors.put(stat, config.getOrSaveObject(PATH + stat.getKey(), stat.getDefaultFloor(), Number.class).doubleValue());
        }
        return new SkillStatFloors(floors);
    }

    /**
     * @return the floor of {@code stat}
     */
    public double getFloor(SkillStat stat) {
        return floors.get(stat);
    }

    /**
     * Keeps a modified value at or above the stat's floor. A skill whose own value is already below the floor, such
     * as a radius of 0, has its own value as the floor instead, so a floor never raises a number above where the
     * skill put it. Counts are rounded down to a whole number.
     *
     * @param base     the value before any modifier
     * @param modified the value after every modifier
     * @return the value to use
     */
    public double apply(SkillStat stat, double base, double modified) {
        final double floor = Math.min(getFloor(stat), Math.max(0, base));
        double value = Math.max(floor, modified);
        if (stat.isCount()) {
            value = Math.floor(value);
        }
        return value;
    }

}
