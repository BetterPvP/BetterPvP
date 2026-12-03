package me.mykindos.betterpvp.champions.champions.skills.level;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import org.bukkit.entity.Player;

/**
 * The strength of the player's skill boost effect for the skill's type, such as a sword skill boost.
 */
@Singleton
public class SkillBoostEffectLevelModifier implements SkillLevelModifier {

    private final EffectManager effects;

    @Inject
    SkillBoostEffectLevelModifier(EffectManager effects) {
        this.effects = effects;
    }

    @Override
    public int getBonusLevels(Player player, Skill skill) {
        if (!BoosterWeaponLevelModifier.gainsWeaponBoosts(skill)) {
            return 0;
        }
        final EffectType boost = ChampionsEffectTypes.getBoostEffectForSkill(skill.getType());
        if (boost == null) {
            return 0;
        }
        return effects.getEffect(player, boost).map(Effect::getAmplifier).orElse(0);
    }

}
