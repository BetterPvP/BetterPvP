package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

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
 * Blood Sphere: its config and description. What it does is {@link BloodSphereInteraction}.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.AREA, SkillTag.OFFENSIVE, SkillTag.HEALTH, SkillTag.TEAM})
public class BloodSphere extends Skill implements CooldownSkill {

    private float growthPerSecond;
    private float growthPerSecondIncreasePerLevel;
    private double expireSeconds;
    private double expireSecondsIncreasePerLevel;
    private double applyRadius;
    private double applyRadiusIncreasePerLevel;
    private double passiveTravelSpeed;
    private double applyTravelSpeed;
    private double damagePerSecond;
    private double damageIncreasePerLevel;
    private double regenPerSecond;
    private double regenIncreasePerLevel;
    private double impactHealthMultiplier;
    private double impactHealthMultiplierIncreasePerLevel;
    private double healthSeconds;
    private double mobHealthModifier;
    private double crimsonTideSteerSpeed;
    private double crimsonTideTurnRate;

    @Inject
    BloodSphere(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public Component[] getDescription(int level) {
        Component damagePerSec = getValueComponent(SkillStat.DAMAGE, this::getDamagePerSecond, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component maxHealthPerSec = getValueComponent(this::getMaxHealthPerSecond, level);
        Component impactMultiplier = Component.text(String.format("%.0f", getImpactHealthMultiplier(level) * 100), NamedTextColor.GREEN);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.blood-sphere.description", damagePerSec, radius, maxHealthPerSec, impactMultiplier, cooldown);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1) * cooldownDecreasePerLevel;
    }

    @Override
    public String getName() {
        return "Blood Sphere";
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    /**
     * The use sends its own "used" message, once the sphere is out.
     */
    @Override
    public boolean displayWhenUsed() {
        return false;
    }

    double getExpireSeconds(int level) {
        return expireSeconds + (expireSecondsIncreasePerLevel * (level - 1));
    }

    float getGrowthPerSecond(int level) {
        return growthPerSecond + (growthPerSecondIncreasePerLevel * (level - 1));
    }

    double getImpactHealthMultiplier(int level) {
        return impactHealthMultiplier + (impactHealthMultiplierIncreasePerLevel * (level - 1));
    }

    double getRadius(int level) {
        return applyRadius + (applyRadiusIncreasePerLevel * (level - 1));
    }

    double getDamagePerSecond(int level) {
        return damagePerSecond + (damageIncreasePerLevel * (level - 1));
    }

    double getMaxHealthPerSecond(int level) {
        return regenPerSecond + (regenIncreasePerLevel * (level - 1));
    }

    double getPassiveTravelSpeed() {
        return passiveTravelSpeed;
    }

    double getApplyTravelSpeed() {
        return applyTravelSpeed;
    }

    /**
     * @return the most a Crimson Tide orb travels at while it is steered, in blocks per second
     */
    double getCrimsonTideSteerSpeed() {
        return crimsonTideSteerSpeed;
    }

    /**
     * @return the most a Crimson Tide orb turns by in a tick while it is steered, in degrees
     */
    double getCrimsonTideTurnRate() {
        return crimsonTideTurnRate;
    }

    double getHealthSeconds() {
        return healthSeconds;
    }

    double getMobHealthModifier() {
        return mobHealthModifier;
    }

    @Override
    public void loadSkillConfig() {
        this.growthPerSecond = getConfig("growthPerSecond", 0.25f, Float.class);
        this.growthPerSecondIncreasePerLevel = getConfig("growthPerSecondIncreasePerLevel", 0.1f, Float.class);
        this.expireSeconds = getConfig("expireSeconds", 3.0, Double.class);
        this.expireSecondsIncreasePerLevel = getConfig("expireSecondsIncreasePerLevel", 1.5, Double.class);
        this.applyRadius = getConfig("applyRadius", 3.0, Double.class);
        this.applyRadiusIncreasePerLevel = getConfig("applyRadiusIncreasePerLevel", 0.0, Double.class);
        this.passiveTravelSpeed = getConfig("passiveTravelSpeed", 16.0, Double.class);
        this.applyTravelSpeed = getConfig("applyTravelSpeed", 6.0, Double.class);
        this.crimsonTideSteerSpeed = getConfig("crimsonTideSteerSpeed", 8.0, Double.class);
        this.crimsonTideTurnRate = getConfig("crimsonTideTurnRate", 12.0, Double.class);
        this.damagePerSecond = getConfig("damagePerSecond", 5.0, Double.class);
        this.damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        this.regenPerSecond = getConfig("regenPerSecond", 8.0, Double.class);
        this.regenIncreasePerLevel = getConfig("regenIncreasePerLevel", 1.0, Double.class);
        this.impactHealthMultiplier = getConfig("impactHealthMultiplier", 0.2, Double.class);
        this.impactHealthMultiplierIncreasePerLevel = getConfig("impactHealthMultiplierIncreasePerLevel", 0.1, Double.class);
        this.healthSeconds = getConfig("healthSeconds", 0.5, Double.class);
        this.mobHealthModifier = getConfig("mobHealthModifier", 0.5, Double.class);
    }
}
