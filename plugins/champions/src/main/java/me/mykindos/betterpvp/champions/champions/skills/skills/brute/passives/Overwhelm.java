package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;

/**
 * Overwhelm: its config and description. What it does is {@link OverwhelmInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE})
public class Overwhelm extends Skill implements PassiveSkill {

    private double bonusDamage;
    private double bonusDamageIncreasePerLevel;
    private double healthOverTarget;
    private double baseMaxDamage;
    private double maxDamageIncreasePerLevel;

    @Inject
    Overwhelm(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Overwhelm";
    }

    @Override
    public Component[] getDescription(int level) {
        Component health = getValueComponent(this::getHealthOverTarget, level, 100, 0, "%");
        Component bonus = getValueComponent(SkillStat.DAMAGE, this::getBonusDamage, level);
        Component max = getValueComponent(SkillStat.DAMAGE, this::getMaxDamage, level);
        return Translations.componentLines(
                "champions.skill.brute.overwhelm.description",
                health,
                bonus,
                max
        );
    }

    public double getMaxDamage(int level) {
        return baseMaxDamage + ((level - 1) * maxDamageIncreasePerLevel);
    }

    public double getBonusDamage(int level) {
        return bonusDamage + bonusDamageIncreasePerLevel * (level - 1);
    }

    public double getHealthOverTarget(int level) {
        return healthOverTarget;
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        bonusDamage = getConfig("bonusDamage", 1.0, Double.class);
        bonusDamageIncreasePerLevel = getConfig("bonusDamageIncreasePerLevel", 0.0, Double.class);
        healthOverTarget = getConfig("healthOverTarget", 0.10, Double.class);
        baseMaxDamage = getConfig("baseMaxDamage", 2.0, Double.class);
        maxDamageIncreasePerLevel = getConfig("maxDamageIncreasePerLevel", 1.0, Double.class);
    }
}
