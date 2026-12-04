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

/**
 * Adrenaline: its config and description. What it does is {@link AdrenalineInteraction}.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.OFFENSIVE})
public class Adrenaline extends Skill implements PassiveSkill {

    private double speedOneHealth;
    private double speedOneHealthIncreasePerLevel;
    private double speedTwoHealth;
    private double speedTwoHealthIncreasePerLevel;

    @Inject
    Adrenaline(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Adrenaline";
    }

    @Override
    public Component[] getDescription(int level) {
        Component speedOne = getValueComponent(this::getSpeedOneHealth, level, 100, 0, "%");
        Component speedTwo = getValueComponent(this::getSpeedTwoHealth, level, 100, 0, "%");
        return Translations.componentLines(
                "champions.skill.brute.adrenaline.description",
                speedOne,
                speedTwo
        );
    }

    public double getSpeedOneHealth(int level) {
        return speedOneHealth + ((level - 1) * speedOneHealthIncreasePerLevel);
    }

    public double getSpeedTwoHealth(int level) {
        return speedTwoHealth + ((level - 1) * speedTwoHealthIncreasePerLevel);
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
        speedOneHealth = getConfig("speedOneHealth", 0.50, Double.class);
        speedOneHealthIncreasePerLevel = getConfig("speedOneHealthIncreasePerLevel", 0.10, Double.class);
        speedTwoHealth = getConfig("speedTwoHealth", 0.20, Double.class);
        speedTwoHealthIncreasePerLevel = getConfig("speedTwoHealthIncreasePerLevel", 0.10, Double.class);
    }
}
