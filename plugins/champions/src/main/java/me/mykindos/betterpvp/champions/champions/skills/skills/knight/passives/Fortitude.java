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
 * Fortitude: its config and description. What it does is {@link FortitudeInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DEFENSIVE, SkillTag.HEALTH})
public class Fortitude extends Skill implements PassiveSkill {
    private double healRate;
    private double baseHeal;
    private double healIncreasePerLevel;
    private double healInterval;

    @Inject
    Fortitude(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Fortitude";
    }

    @Override
    public Component[] getDescription(int level) {
        Component maxHeal = getValueComponent(this::getMaxHeal, level);
        Component healRate = getValueComponent(this::getHealRate, level);
        Component healInterval = getValueComponent(this::getHealInterval, level);
        return Translations.componentLines(
                "champions.skill.knight.fortitude.description",
                maxHeal,
                healRate,
                healInterval
        );
    }

    public double getMaxHeal(int level) {
        return baseHeal + ((level -1) * healIncreasePerLevel);
    }
    public double getHealRate(int level) {
        return healRate;
    }

    public double getHealInterval(int level) {
        return healInterval;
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
        healRate = getConfig("healRate", 2.5, Double.class);
        baseHeal = getConfig("baseHeal", 7.5, Double.class);
        healIncreasePerLevel = getConfig("healIncreasePerLevel", 2.5, Double.class);
        healInterval = getConfig("healInterval", 1.5, Double.class);
    }
}
