package me.mykindos.betterpvp.champions.champions.skills.level;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import org.bukkit.entity.Player;

/**
 * One level for a skill while the player holds a booster (gold or netherite) weapon of the skill's type.
 */
@Singleton
public class BoosterWeaponLevelModifier implements SkillLevelModifier {

    @Inject
    BoosterWeaponLevelModifier() {
    }

    @Override
    public int getBonusLevels(Player player, Skill skill) {
        if (!gainsWeaponBoosts(skill)) {
            return 0;
        }
        return SkillWeapons.isHolding(player, skill.getType()) && SkillWeapons.hasBooster(player) ? 1 : 0;
    }

    /**
     * Passives such as Intimidation and Backstab gain no levels from boosters or skill boosts, apart from toggles.
     */
    static boolean gainsWeaponBoosts(Skill skill) {
        return !skill.getType().isPassive() || skill instanceof ToggledSkill;
    }

}
