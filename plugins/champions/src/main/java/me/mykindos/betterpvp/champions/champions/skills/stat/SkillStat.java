package me.mykindos.betterpvp.champions.champions.skills.stat;

/**
 * A number of a skill that something outside the skill, such as an augment, can change through
 * {@link SkillStatService}. Each stat has a floor that the modified value never goes below.
 */
public enum SkillStat {

    /** Seconds before the skill can be used again. */
    COOLDOWN("cooldown", 0.1, false),
    /** Energy the skill costs, once or per second. */
    ENERGY("energy", 0, false),
    /** Damage the skill deals. */
    DAMAGE("damage", 0, false),
    /** Health the skill restores. */
    HEALING("healing", 0, false),
    /** Seconds an effect, field or buff of the skill lasts. */
    DURATION("duration", 0, false),
    /** Blocks the skill's area reaches out to. */
    RADIUS("radius", 0.5, false),
    /** Blocks the skill reaches in a line, such as a teleport or a hook. */
    RANGE("range", 0.5, false),
    /** How fast a charge skill fills, per second. */
    CHARGE_RATE("charge-rate", 0, false),
    /** Projectiles the skill fires. */
    PROJECTILE_COUNT("projectile-count", 0, true),
    /** Targets the skill can hit or jump to. */
    TARGET_COUNT("target-count", 0, true),
    /** Uses the skill holds before it must recharge: 1 for a skill with a plain cooldown. */
    CHARGES("charges", 1, true);

    private final String key;
    private final double defaultFloor;
    private final boolean count;

    SkillStat(String key, double defaultFloor, boolean count) {
        this.key = key;
        this.defaultFloor = defaultFloor;
        this.count = count;
    }

    /**
     * @return the stat's name in config, such as {@code charge-rate}
     */
    public String getKey() {
        return key;
    }

    /**
     * @return the floor used when config doesn't set one
     */
    public double getDefaultFloor() {
        return defaultFloor;
    }

    /**
     * @return whether the stat counts things, so that a modified value is rounded down to a whole number
     */
    public boolean isCount() {
        return count;
    }

}
