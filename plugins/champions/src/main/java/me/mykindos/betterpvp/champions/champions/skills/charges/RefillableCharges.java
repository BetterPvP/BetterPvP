package me.mykindos.betterpvp.champions.champions.skills.charges;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A skill's behaviour that keeps charges of its own, such as Flash's, rather than {@link SkillCharges}. Implemented
 * by the skill's interaction, so {@link SkillCooldowns#makeReady} can refill them.
 */
public interface RefillableCharges {

    /**
     * Fills the player's charges of the skill to its maximum.
     */
    void refillCharges(@NotNull Player player);
}
