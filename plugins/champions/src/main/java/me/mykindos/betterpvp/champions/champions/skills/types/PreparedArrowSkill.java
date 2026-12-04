package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A bow skill that is used by preparing it: a click readies it, and the next arrow the player shoots carries it.
 * Every {@link PrepareArrowSkill} is one. A prepared-arrow skill that runs on interactions (CLANS-218) implements only
 * this, since {@code PrepareArrowSkill} brings the listeners its interaction replaces. Lore, the "prepared" message
 * and the costs read this rather than {@code PrepareArrowSkill}, so the skill reads the same whichever way it runs.
 */
public interface PreparedArrowSkill extends CooldownSkill {

    /**
     * A prepared arrow's cooldown can be cancelled, as it always could.
     */
    @Override
    default boolean isCancellable() {
        return true;
    }
}
