package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Explosive Arrow: the next arrow explodes where it lands. Its behaviour is {@link ExplosiveArrowInteraction}.
 */
@Singleton
@Getter
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.AREA, SkillTag.OFFENSIVE})
public class ExplosiveArrow extends Skill implements PreparedArrowSkill {

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double radiusIncreasePerLevel;
    private double radius;
    private double velocityMultiplier;
    private boolean groundBoost;
    private double yMax;
    private double yAdd;

    @Inject
    ExplosiveArrow(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Explosive Arrow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.explosive-arrow.description", damage, radius, cooldown);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);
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

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 3.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        velocityMultiplier = getConfig("velocityMultiplier", 1.2, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        groundBoost = getConfig("groundBoost", true, Boolean.class);
        yAdd = getConfig("yAdd", 0.8, Double.class);
        yMax = getConfig("yMax", 0.8, Double.class);
    }
}
