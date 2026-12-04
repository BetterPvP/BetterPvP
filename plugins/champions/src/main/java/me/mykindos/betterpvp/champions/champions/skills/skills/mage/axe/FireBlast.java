package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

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


import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE;

/**
 * Fire Blast, on right click with an axe: a fireball that explodes where it lands, knocking everyone near back,
 * burning and hurting enemies and sparing allies their fall. Its behaviour is {@link FireBlastInteraction}; this class
 * holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL, SkillTag.AREA, SkillTag.OFFENSIVE, SkillTag.FIRE})
@Getter
public class FireBlast extends Skill implements CooldownSkill {

    private double speed;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseFireDuration;
    private double fireDurationIncreasePerLevel;
    private double radius;
    private double radiusIncreasePerLevel;
    private double velocityMultiplier;
    private double yAdd;
    private double yMax;
    private boolean groundBoost;
    private double fallDamageLimit;

    @Inject
    FireBlast(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Fire Blast";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component fireDuration = getValueComponent(SkillStat.DURATION, this::getFireDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.mage.fire-blast.description", radius, damage, fireDuration, cooldown);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getFireDuration(int level) {
        return baseFireDuration + ((level - 1) * fireDurationIncreasePerLevel);
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);

    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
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
        fallDamageLimit = getConfig("fallDamageLimit", 8.0, Double.class);
        speed = getConfig("speed", 0.3, Double.class);
        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        baseFireDuration = getConfig("baseFireDuration", 1.0, Double.class);
        fireDurationIncreasePerLevel = getConfig("fireDurationIncreasePerLevel", 0.4, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        velocityMultiplier = getConfig("velocityMultiplier", 2.0, Double.class);
        yAdd = getConfig("yAdd", 0.4, Double.class);
        yMax = getConfig("yMax", 0.8, Double.class);
        groundBoost = getConfig("groundBoost", true, Boolean.class);

    }

}