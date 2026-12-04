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
 * Bloodshed: its config and description. What it does is {@link BloodshedInteraction}.
 */
@Singleton
@SkillTags({SkillTag.AREA, SkillTag.BUFF, SkillTag.OFFENSIVE, SkillTag.HEALTH, SkillTag.TEAM})
public class Bloodshed extends Skill implements CooldownSkill {

    private double radius;
    private double radiusIncreasePerLevel;
    private double duration;
    private double durationIncreasePerLevel;
    private int speedStrength;
    private double baseHealthReduction;
    private double healthReductionDecreasePerLevel;
    private double baseHealthReductionPerPlayerAffected;
    private double healthReductionPerPlayerAffectedDecreasePerLevel;

    @Inject
    Bloodshed(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Bloodshed";
    }

    @Override
    public Component[] getDescription(int level) {
        Component healthReduction = getValueComponent(this::getHealthReduction, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component healthReductionPerPlayer = getValueComponent(this::getHealthReductionPerPlayerAffected, level);
        Component speedII = Translations.component("champions.skill.effect.speed",
                Component.text("II")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.warlock.bloodshed.description", healthReduction, radius, duration, cooldown, healthReductionPerPlayer, speedII);
    }

    public double getHealthReduction(int level) {
        return baseHealthReduction - ((level -1) * healthReductionDecreasePerLevel);
    }

    public double getHealthReductionPerPlayerAffected(int level) {
        return baseHealthReductionPerPlayerAffected - ((level - 1) * healthReductionPerPlayerAffectedDecreasePerLevel);
    }

    public double getDuration(int level) {
        return duration + ((level - 1) * durationIncreasePerLevel);
    }

    public double getRadius(int level) {
        return radius + ((level -1) * radiusIncreasePerLevel);
    }

    /** The speed duration before level scaling, which is what the speed has always lasted. */
    double getBaseDuration() {
        return duration;
    }

    /** The radius before level scaling; allies are found within this plus the level, as always. */
    double getBaseRadius() {
        return radius;
    }

    int getSpeedStrength() {
        return speedStrength;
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

    @Override
    public void loadSkillConfig() {
        radius = getConfig("radius", 5.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1.0, Double.class);
        duration = getConfig("duration", 9.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
        speedStrength = getConfig("speedStrength", 2, Integer.class);
        baseHealthReduction = getConfig("baseHealthReduction", 8.0, Double.class);
        healthReductionDecreasePerLevel = getConfig("healthReductionDecreasePerLevel", 1.0, Double.class);
        baseHealthReductionPerPlayerAffected = getConfig("baseHealthReductionPerPlayerAffected", 1.0, Double.class);
        healthReductionPerPlayerAffectedDecreasePerLevel = getConfig("healthReductionPerPlayerAffectedDecreasePerLevel", 0.0, Double.class);
    }
}
