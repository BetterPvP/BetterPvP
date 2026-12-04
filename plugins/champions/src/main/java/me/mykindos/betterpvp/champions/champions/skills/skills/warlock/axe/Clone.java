package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Clone: its config and description. What it does is {@link CloneInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DEBUFF, SkillTag.OFFENSIVE, SkillTag.DEFENSIVE, SkillTag.HEALTH})
public class Clone extends Skill implements CooldownSkill {

    private double duration;
    private double durationIncreasePerLevel;
    private double baseHealth;

    private double baseHealthReduction;
    private double healthReductionDecreasePerLevel;

    private double healthPerEnemyHit;

    private double leapStrength;
    private double effectDuration;
    private int blindnessLevel;
    private int slownessLevel;

    @Inject
    Clone(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Clone";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component baseHealth = getValueComponent(this::getBaseHealth, level);
        Component healthRegen = getValueComponent(this::getHealthRegen, level);
        Component effectDuration = getValueComponent(SkillStat.DURATION, this::getBaseEffectDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component blindnessII = Translations.component("champions.skill.effect.blindness",
                Component.text("II")).color(NamedTextColor.WHITE);
        Component slownessI = Translations.component("champions.skill.effect.slowness",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component knockback = Translations.component("champions.skill.effect.knockback.name").color(NamedTextColor.WHITE);
        Component hint = Translations.component("champions.skill.label.hint").color(NamedTextColor.GREEN);
        return Translations.componentLines("champions.skill.warlock.clone.description", duration, baseHealth, healthRegen, effectDuration, cooldown, blindnessII, slownessI, knockback, hint);
    }

    double getBaseHealth(int level) {
        return baseHealth;
    }

    double getBaseEffectDuration(int level) {
        return effectDuration;
    }

    double getHealthRegen(int level) {
        return healthPerEnemyHit;
    }

    public double getDuration(int level) {
        return duration + (durationIncreasePerLevel * (level - 1));
    }

    public double getHealthReduction(int level) {
        return baseHealthReduction - ((level - 1) * healthReductionDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    double getLeapStrength() {
        return leapStrength;
    }

    int getBlindnessLevel() {
        return blindnessLevel;
    }

    int getSlownessLevel() {
        return slownessLevel;
    }

    @Override
    public void loadSkillConfig() {
        duration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.5, Double.class);

        baseHealthReduction = getConfig("baseHealthReduction", 0.0, Double.class);
        healthReductionDecreasePerLevel = getConfig("healthReductionDecreasePerLevel", 0.0, Double.class);

        baseHealth = getConfig("baseHealth", 10.0, Double.class);

        healthPerEnemyHit = getConfig("healthPerEnemyHit", 2.0, Double.class);

        leapStrength = getConfig("leapStrength", 2.0, Double.class);
        blindnessLevel = getConfig("blindnessLevel", 2, Integer.class);
        slownessLevel = getConfig("slownessLevel", 1, Integer.class);
        effectDuration = getConfig("effectDuration", 1.0, Double.class);
    }
}
