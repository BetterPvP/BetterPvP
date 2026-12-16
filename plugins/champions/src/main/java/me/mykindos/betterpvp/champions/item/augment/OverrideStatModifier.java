package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModifier;
import org.bukkit.entity.Player;

/**
 * Applies a behaviour override's own numbers (CLANS-220), such as Multishot's ×1.2 cooldown or Shadowstep's +2 s, to
 * the skill it rewrites, for the player it rewrites it for and nobody else. The numbers are the augment's
 * {@link OverrideStats}, and the override that applies is the one {@link OverrideChoice} picks, as it does for the
 * player's chain, so the numbers and the behaviour always go together.
 */
@Singleton
public class OverrideStatModifier implements SkillStatModifier {

    private final OverrideChoice choice;

    @Inject
    OverrideStatModifier(OverrideChoice choice) {
        this.choice = choice;
    }

    @Override
    public SkillStatModification getModification(Player player, Skill skill, SkillStat stat) {
        if (player == null) {
            return SkillStatModification.NONE;
        }
        return choice.choose(player, skill)
                .map(chosen -> chosen.augment().augment().getOverrideStats().change(
                        new OverrideStats.Use(player, skill, chosen.own(), chosen.augment().tier()), stat))
                .orElse(SkillStatModification.NONE);
    }
}
