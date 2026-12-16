package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A bow skill that is used by preparing it: a click readies it, and the next arrow the player shoots carries it.
 * Its interaction extends {@code PreparedArrowSkillInteraction} (CLANS-218); lore, the "prepared" message and the
 * costs read this.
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
