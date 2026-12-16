package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Mark Of The Wolf: its config and description. What it does is {@link MarkOfTheWolfInteraction}.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.BUFF, SkillTag.DEBUFF, SkillTag.OFFENSIVE, SkillTag.TEAM})
public class MarkOfTheWolf extends Skill implements PreparedArrowSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double baseExtraDamage;
    private double extraDamageIncreasePerLevel;
    private int speedStrength;

    @Inject
    MarkOfTheWolf(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Mark Of The Wolf";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component extraDamage = getValueComponent(SkillStat.DAMAGE, this::getExtraDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component markOfTheWolf = Translations.component("champions.skill.ranger.mark-of-the-wolf.name").color(NamedTextColor.WHITE);
        Component speedIII = Translations.component("champions.skill.effect.speed",
                Component.text("III")).color(NamedTextColor.WHITE);
        Component glowing = Translations.component("champions.skill.effect.glowing.name").color(NamedTextColor.WHITE);
        Component darkness = Translations.component("champions.skill.effect.darkness.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.mark-of-the-wolf.description", duration, extraDamage, cooldown, markOfTheWolf, speedIII, glowing, darkness);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }


    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    public double getExtraDamage(int level) {
        return baseExtraDamage + ((level - 1) * extraDamageIncreasePerLevel);
    }

    public int getSpeedStrength(int level) {
        return speedStrength;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.5, Double.class);
        baseExtraDamage = getConfig("baseExtraDamage", 2.0, Double.class);
        extraDamageIncreasePerLevel = getConfig("extraDamageIncreasePerLevel", 0.5, Double.class);
        speedStrength = getConfig("speedStrength", 3, Integer.class);
    }
}