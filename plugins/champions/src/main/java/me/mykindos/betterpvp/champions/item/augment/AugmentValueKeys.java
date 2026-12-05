package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.blocks;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.degrees;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.increase;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.multiplier;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.number;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.percent;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.reduction;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKey.seconds;

/**
 * The value keys of the augments, each declared once: an augment's entry (in its class's {@code <Class>Augments}
 * module or {@link GenericAugments}) gives it defaults under them and its override reads them back. Several augments share a key where the value means the same thing,
 * such as {@link #DAMAGE} or {@link #CHARGES}; each augment still has its own defaults and its own config path.
 * <p>
 * The names are the value names in {@code augments.yml} and in {@code champions.augment.value.<name>}, so they must
 * not change.
 */
public final class AugmentValueKeys {

    // Level augments
    public static final AugmentValueKey LEVELS = number("levels");

    // Stat augments, named after the stat they change (see AugmentStatModifier)
    public static final AugmentValueKey COOLDOWN_REDUCTION = reduction(SkillStat.COOLDOWN);
    public static final AugmentValueKey ENERGY_REDUCTION = reduction(SkillStat.ENERGY);
    public static final AugmentValueKey DAMAGE_INCREASE = increase(SkillStat.DAMAGE);
    public static final AugmentValueKey DURATION_INCREASE = increase(SkillStat.DURATION);
    public static final AugmentValueKey RADIUS_INCREASE = increase(SkillStat.RADIUS);

    // Behaviour overrides
    public static final AugmentValueKey ALLIES = number("allies");
    public static final AugmentValueKey ARC = degrees("arc");
    public static final AugmentValueKey BOMBLETS = number("bomblets");
    public static final AugmentValueKey CARRY = seconds("carry");
    public static final AugmentValueKey CHANNEL = seconds("channel");
    public static final AugmentValueKey CHARGES = number("charges");
    public static final AugmentValueKey COOLDOWN_INCREASE = seconds("cooldown-increase");
    public static final AugmentValueKey COOLDOWN_MULTIPLIER = multiplier("cooldown-multiplier");
    public static final AugmentValueKey COOLDOWN_ON_HIT = percent("cooldown-on-hit");
    /** Quickdraw's: seconds taken off the cooldown per hit. */
    public static final AugmentValueKey COOLDOWN_SECONDS_PER_HIT = seconds("cooldown-per-hit");
    /** Aftershock's: the share of the cooldown taken off per hit. */
    public static final AugmentValueKey COOLDOWN_SHARE_PER_HIT = percent("cooldown-per-hit");
    public static final AugmentValueKey DAMAGE = percent("damage");
    /** Phalanx's: how much less damage the allies behind the stance take. */
    public static final AugmentValueKey DAMAGE_REDUCTION = percent("damage-reduction");
    public static final AugmentValueKey DELAY = seconds("delay");
    public static final AugmentValueKey ENEMIES = number("enemies");
    public static final AugmentValueKey EXPOSURE = seconds("exposure");
    public static final AugmentValueKey FALL_DAMAGE_MULTIPLIER = multiplier("fall-damage-multiplier");
    public static final AugmentValueKey GROWTH_PER_SECOND = blocks("growth-per-second");
    public static final AugmentValueKey HEAL_MULTIPLIER = multiplier("heal-multiplier");
    public static final AugmentValueKey HEALTH_THRESHOLD = percent("health-threshold");
    public static final AugmentValueKey HEIGHT = blocks("height");
    public static final AugmentValueKey HOVER = seconds("hover");
    public static final AugmentValueKey JUMPS = number("jumps");
    public static final AugmentValueKey MAX_GROWTH = blocks("max-growth");
    public static final AugmentValueKey PIERCES = number("pierces");
    public static final AugmentValueKey PROJECTILES = number("projectiles");
    public static final AugmentValueKey PULSE = seconds("pulse");
    public static final AugmentValueKey RADIUS = blocks("radius");
    public static final AugmentValueKey RADIUS_MULTIPLIER = multiplier("radius-multiplier");
    public static final AugmentValueKey RANGE = blocks("range");
    public static final AugmentValueKey SPEED_LEVEL = number("speed-level");
    public static final AugmentValueKey SPREAD = degrees("spread");
    public static final AugmentValueKey STRENGTH = percent("strength");
    public static final AugmentValueKey STRENGTH_INCREASE = percent("strength-increase");
    public static final AugmentValueKey STUN = seconds("stun");
    public static final AugmentValueKey VELOCITY_INCREASE = percent("velocity-increase");
    public static final AugmentValueKey WIDTH = blocks("width");

    private AugmentValueKeys() {
    }
}
