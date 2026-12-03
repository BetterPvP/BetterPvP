package me.mykindos.betterpvp.champions.champions.skills.level;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

/**
 * The one place a skill's effective level is worked out: the level the player's build gives it, plus the bonus of
 * every bound {@link SkillLevelModifier}. The level has no cap, so it can go past the skill's max level.
 */
@Singleton
public class SkillLevelService {

    private final List<SkillLevelModifier> modifiers;

    @Inject
    public SkillLevelService(Set<SkillLevelModifier> modifiers) {
        this.modifiers = List.copyOf(modifiers);
    }

    /**
     * @return the level of {@code skill} for {@code player}, 0 if their active build doesn't hold it
     */
    public int getEffectiveLevel(Player player, Skill skill) {
        return getEffectiveLevel(player, skill, skill.getBuildLevel(player));
    }

    /**
     * @param buildLevel the level the player's build gives the skill, 0 if it isn't equipped
     * @return the level of {@code skill} for {@code player} with every modifier's bonus added
     */
    public int getEffectiveLevel(Player player, Skill skill, int buildLevel) {
        if (buildLevel <= 0) {
            return 0;
        }

        // Passives stop working in spectator
        if (skill instanceof PassiveSkill passive && player.getGameMode() == GameMode.SPECTATOR
                && !passive.enabledInSpectator()) {
            return 0;
        }

        int level = buildLevel;
        for (SkillLevelModifier modifier : modifiers) {
            level += modifier.getBonusLevels(player, skill);
        }
        return level;
    }

}
