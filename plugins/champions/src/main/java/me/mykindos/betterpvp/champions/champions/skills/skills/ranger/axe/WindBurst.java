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
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Wind Burst: its config and description. What it does is {@link WindBurstInteraction}.
 */
@Singleton
@Getter
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.MOVEMENT, SkillTag.AREA})
public class WindBurst extends Skill implements CooldownSkill {

    private double cooldownDecreasePerLevel;
    private double damageIncreasePerLevel;
    private double damage;
    private double radius;
    private double velocity;
    private double radiusIncreasePerLevel;
    private double particleSpeed;
    private int burstDuration;
    private double yMax;
    private double yAdd;
    private double selfVelocity;
    private double yAddSelf;
    private double yMaxSelf;
    private double fallDamageLimit;
    private double ySetSelf;
    private double ySet;

    @Inject
    WindBurst(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Wind Burst";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.wind-burst.description", radius, damage, cooldown);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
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
        return SkillType.AXE;
    }




    @Override
    public void loadSkillConfig() {
        damage = getConfig("damage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        cooldownDecreasePerLevel = getConfig("cooldownDecreasePerLevel", 2.0, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        velocity = getConfig("velocity", 1.0, Double.class);
        selfVelocity = getConfig("selfVelocity", 0.5, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        particleSpeed = getConfig("particleSpeed", 0.0, Double.class);
        burstDuration = getConfig("burstDuration", 5, Integer.class);
        yAdd = getConfig("yAdd", 0.6, Double.class);
        yMax = getConfig("yMax", 0.8, Double.class);
        yAddSelf = getConfig("yAddSelf", 0.8, Double.class);
        yMaxSelf = getConfig("yMaxSelf", 0.8, Double.class);
        fallDamageLimit = getConfig("fallDamageLimit", 20.0, Double.class);
        ySetSelf = getConfig("ySetSelf", 1.0, Double.class);
        ySet = getConfig("ySet", 0.0, Double.class);
    }
}