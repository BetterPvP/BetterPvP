package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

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

/**
 * Sacrifice: its config and description. What it does is {@link SacrificeInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Sacrifice extends Skill implements PassiveSkill {

    private double basePercentage;

    private double percentageIncreasePerLevel;

    @Inject
    Sacrifice(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Sacrifice";
    }

    @Override
    public Component[] getDescription(int level) {
        Component percentage = getValueComponent(this::getPercentage, level, 100, 0, "%");
        return Translations.componentLines(
                "champions.skill.knight.sacrifice.description",
                percentage,
                percentage
        );
    }

    public double getPercentage(int level) {
        return basePercentage + ((level - 1) * percentageIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    public void loadSkillConfig() {
        basePercentage = getConfig("basePercentage", 0.08, Double.class);
        percentageIncreasePerLevel = getConfig("percentageIncreasePerLevel", 0.08, Double.class);
    }
}
