package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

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
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Bloodthirst: its config and description. What it does is {@link BloodthirstInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.BUFF})
public class Bloodthirst extends Skill implements PassiveSkill {

    private double baseHealthPercent;

    private double healthPercentIncreasePerLevel;

    private int speedStrength;

    @Inject
    Bloodthirst(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Bloodthirst";
    }

    @Override
    public Component[] getDescription(int level) {
        Component healthPercent = Component.text(String.format("%.0f", getHealthPercent(level) * 100), NamedTextColor.GREEN);
        Component speedRoman = Component.text(UtilFormat.getRomanNumeral(speedStrength), NamedTextColor.GREEN);
        return Translations.componentLines("champions.skill.warlock.bloodthirst.description", healthPercent, speedRoman);
    }

    public double getHealthPercent(int level) {
        return baseHealthPercent + (level - 1) * healthPercentIncreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    int getSpeedStrength() {
        return speedStrength;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        baseHealthPercent = getConfig("baseHealthPercent", 0.40, Double.class);
        healthPercentIncreasePerLevel = getConfig("healthPercentIncreasePerLevel", 0.1, Double.class);

        speedStrength = getConfig("speedStrength", 2, Integer.class);
    }
}
