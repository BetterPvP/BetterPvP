package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Agility: its config and description. What it does is {@link AgilityInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.BUFF, SkillTag.DEFENSIVE})
public class Agility extends Skill implements CooldownSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double baseDamageReduction;
    private double damageReductionIncreasePerLevel;
    private double baseMissedSwings;
    @Getter
    private int speedStrength;
    private double missedSwingsIncreasePerLevel;

    @Inject
    Agility(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Agility";
    }

    @Override
    public Component[] getDescription(int level) {
        Component speed = Translations.component("champions.skill.effect.speed",
                Component.text(UtilFormat.getRomanNumeral(speedStrength))).color(NamedTextColor.WHITE);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component damageReduction = getValueComponent(this::getDamageReduction, level, 100, 0);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.agility.description", speed, duration, damageReduction, cooldown);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + ((level - 1) * damageReductionIncreasePerLevel);
    }

    public double getMaxMissedSwings(int level) {
        return baseMissedSwings + ((level - 1) * missedSwingsIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }


    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        baseDamageReduction = getConfig("baseDamageReduction", 60.0, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 0.0, Double.class);
        speedStrength = getConfig("speedStrength", 3, Integer.class);
        baseMissedSwings = getConfig("baseMissedSwings", 1.0, Double.class);
        missedSwingsIncreasePerLevel = getConfig("missedSwingsIncreasePerLevel", 0.0, Double.class);
    }
}
