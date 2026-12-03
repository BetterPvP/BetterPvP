package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * Floors for the values that shrink as a skill levels up. Levels have no cap, so a linear formula can reach 0 or go
 * negative past a skill's max level; these keep a cooldown positive and a cost that is charged from dropping to nothing.
 */
public final class SkillValueFloors {

    /** The shortest cooldown, in seconds, a skill can have. */
    public static final double MIN_COOLDOWN = 0.1;

    /** The smallest share of its level 1 cost an energy cost can drop to. */
    public static final double MIN_ENERGY_SHARE = 0.1;

    private SkillValueFloors() {
    }

    public static double cooldown(double cooldown) {
        return Math.max(MIN_COOLDOWN, cooldown);
    }

    /**
     * @param cost          the cost at the level asked for
     * @param levelOneCost  the cost at level 1. A skill that costs nothing at level 1 stays free.
     */
    public static float energy(float cost, float levelOneCost) {
        if (levelOneCost <= 0) {
            return Math.max(0, cost);
        }
        return (float) Math.max(levelOneCost * MIN_ENERGY_SHARE, cost);
    }

}
