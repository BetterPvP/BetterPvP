package me.mykindos.betterpvp.champions.champions.skills.level;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import org.bukkit.entity.Player;

/**
 * Adds levels to a skill a player has equipped, on top of the level their build gives it. Bind one into the set with
 * {@code @Binds @IntoSet SkillLevelModifier} and {@link SkillLevelService} adds its bonus to every skill's level.
 * <p>
 * The level is read on every activation, description render and passive tick, so a modifier must be cheap and pure:
 * read the player's state, change nothing.
 */
@FunctionalInterface
public interface SkillLevelModifier {

    /**
     * @return the levels to add to {@code skill} for {@code player}, 0 for none
     */
    int getBonusLevels(Player player, Skill skill);

}
