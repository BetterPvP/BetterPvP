package me.mykindos.betterpvp.champions.champions.skills.stat;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import org.bukkit.entity.Player;

/**
 * Changes a number of a skill for a player, such as its cooldown or damage. Bind one into the set with
 * {@code @Binds @IntoSet SkillStatModifier} and {@link SkillStatService} applies it to every stat lookup.
 * <p>
 * Stats are read on every activation, hit, tick and description render, so a modifier must be cheap and pure:
 * read the player's state, change nothing.
 */
@FunctionalInterface
public interface SkillStatModifier {

    /**
     * @return how this modifier changes {@code stat} of {@code skill} for {@code player},
     * {@link SkillStatModification#NONE} for not at all
     */
    SkillStatModification getModification(Player player, Skill skill, SkillStat stat);

}
