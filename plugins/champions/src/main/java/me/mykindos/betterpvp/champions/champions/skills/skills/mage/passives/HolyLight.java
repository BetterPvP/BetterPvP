package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.DEFENSIVE, SkillTag.HEALTH, SkillTag.TEAM})
public class HolyLight extends Skill implements PassiveSkill {

    public double baseRadius;
    public double radiusIncreasePerLevel;
    public int allyRegenerationStrength;
    public int regenerationStrength;
    public double baseDuration;
    public double durationIncreasePerLevel;

    @Inject
    HolyLight(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Holy Light";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component regenerationI = Translations.component("champions.skill.effect.regeneration",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component regenerationII = Translations.component("champions.skill.effect.regeneration",
                Component.text("II")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.holy-light.description", radius, regenerationI, regenerationII);
    }

    public double getRadius(int level) {
        return baseRadius + ((level-1) * radiusIncreasePerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level-1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 8.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1.0, Double.class);
        baseDuration = getConfig("baseDuration", 7.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
        regenerationStrength = getConfig("regenerationStrength", 1, Integer.class);
        allyRegenerationStrength = getConfig("allyRegenerationStrength", 2, Integer.class);
    }
}
