package me.mykindos.betterpvp.champions.item.augment;

/**
 * What a {@link SkillAugment} does to the skills it targets.
 */
public enum AugmentKind {

    /** Adds levels to the skills it targets. */
    LEVEL,
    /** Changes one number of the skills it targets, such as cooldown or damage. */
    STAT,
    /** Changes how every targeted skill with a tag works, such as Multishot on projectile skills. */
    GENERIC_OVERRIDE,
    /** Rewrites one named skill. */
    SKILL_OVERRIDE;

    /**
     * @return whether this kind replaces how a skill works, so at most one applies to a skill for a player
     */
    public boolean isOverride() {
        return this == GENERIC_OVERRIDE || this == SKILL_OVERRIDE;
    }
}
