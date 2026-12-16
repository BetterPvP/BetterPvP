package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

/**
 * Precision: its config and description. What it does is {@link PrecisionInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Precision extends Skill implements PassiveSkill {

    private double baseDamage;

    private double damageIncreasePerLevel;

    @Inject
    Precision(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Precision";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        return Translations.componentLines("champions.skill.ranger.precision.description", damage);
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }


    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 0.5, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
    }
}
