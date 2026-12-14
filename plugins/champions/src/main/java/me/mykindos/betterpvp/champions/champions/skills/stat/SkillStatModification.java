package me.mykindos.betterpvp.champions.champions.skills.stat;

/**
 * How one {@link SkillStatModifier} changes a stat. {@link SkillStatService} combines the modifications of every
 * modifier into {@code (base + Σ flat) × (1 + Σ increase) × Π multiplier}, then applies the stat's floor.
 * <p>
 * Increases add up before they multiply, so two +10% damage augments give +20%. Reductions such as a −20% cooldown
 * augment are multipliers ({@code 0.8}), and each copy multiplies separately, so four of them give ×0.41 rather
 * than ×0.2.
 *
 * @param flat       added to the base value
 * @param increase   fraction added to the increase pool, e.g. {@code 0.1} for +10%
 * @param multiplier multiplied into the result, e.g. {@code 0.8} for −20%
 */
public record SkillStatModification(double flat, double increase, double multiplier) {

    /** Changes nothing. */
    public static final SkillStatModification NONE = new SkillStatModification(0, 0, 1);

    public static SkillStatModification flat(double flat) {
        return new SkillStatModification(flat, 0, 1);
    }

    public static SkillStatModification increase(double increase) {
        return new SkillStatModification(0, increase, 1);
    }

    public static SkillStatModification multiplier(double multiplier) {
        return new SkillStatModification(0, 0, multiplier);
    }

    /**
     * @return this modification followed by {@code other}: flats and increases add, multipliers multiply
     */
    public SkillStatModification and(SkillStatModification other) {
        return new SkillStatModification(flat + other.flat, increase + other.increase, multiplier * other.multiplier);
    }

    /**
     * @return whether this modification changes nothing
     */
    public boolean isNone() {
        return flat == 0 && increase == 0 && multiplier == 1;
    }

    /**
     * @return {@code base} with this modification applied, before any floor
     */
    public double applyTo(double base) {
        return (base + flat) * (1 + increase) * multiplier;
    }

}
