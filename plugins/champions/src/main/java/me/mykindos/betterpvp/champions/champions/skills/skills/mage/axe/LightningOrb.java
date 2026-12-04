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
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Lightning Orb, on right click with an axe: an orb that bursts after a delay or on the first enemy it touches,
 * striking, shocking, slowing and hurting every enemy near it. Its behaviour is {@link LightningOrbInteraction}; this
 * class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.AREA, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class LightningOrb extends Skill implements CooldownSkill {

    private double delay;
    private double baseRadius;
    private double delayDecreasePerLevel;
    private double radiusIncreasePerLevel;
    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    @Getter
    private int slowStrength;
    private double baseShockDuration;
    private double shockDurationIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    @Getter
    private double velocityStrength;

    @Inject
    LightningOrb(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Lightning Orb";
    }

    @Override
    public Component[] getDescription(int level) {
        Component delay = getValueComponent(this::getDelay, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component shockDuration = getValueComponent(SkillStat.DURATION, this::getShockDuration, level);
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component shocking = Translations.component("champions.skill.effect.shocking.name").color(NamedTextColor.WHITE);
        Component slownessII = Translations.component("champions.skill.effect.slowness",
                Component.text("II")).color(NamedTextColor.WHITE);
        Component shock = Translations.component("champions.skill.effect.shock.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.lightning-orb.description", delay, radius, damage, shockDuration, slowDuration, cooldown, shocking, slownessII, shock);
    }

    public double getDelay(int level) {
        return delay - ((level - 1) * delayDecreasePerLevel);
    }

    public double getRadius(int level) {
        return baseRadius + (level - 1) * radiusIncreasePerLevel;
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getShockDuration(int level) {
        return baseShockDuration + ((level - 1) * shockDurationIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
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
        baseRadius = getConfig("radiusDistance", 4.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.5, Double.class);

        baseSlowDuration = getConfig("slowDuration", 4.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);
        slowStrength = getConfig("slowStrength", 2, Integer.class);

        baseShockDuration = getConfig("baseShockDuration", 2.0, Double.class);
        shockDurationIncreasePerLevel = getConfig("shockDurationIncreasePerLevel", 0.0, Double.class);

        baseDamage = getConfig("baseDamage", 6.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);

        velocityStrength = getConfig("velocityStrength", 3.0, Double.class);

        delay = getConfig("delay", 3.0, Double.class);
        delayDecreasePerLevel = getConfig("delayDecreasePerLevel", 0.0, Double.class);
    }

}