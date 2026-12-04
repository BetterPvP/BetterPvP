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
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Napalm Arrow: the next arrow bursts into a field of napalm where it lands. Its behaviour is
 * {@link NapalmArrowInteraction}.
 * <p>
 * The field's {@link #getRadius radius} is how far its flames are thrown out. It isn't in the description; it is there
 * so the area augments (Expanse, Concentrated) have a number to change, which scales how far the flames spread.
 */
@Singleton
@Getter
@SkillTags({SkillTag.PROJECTILE, SkillTag.AREA, SkillTag.OFFENSIVE, SkillTag.FIRE})
public class NapalmArrow extends Skill implements PreparedArrowSkill {

    private double baseBurnDuration;
    private double burnDurationIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseDuration;
    private double durationIncreasePerLevel;
    private double velocityMultiplier;
    private double yComponentVelocityMultiplier;
    private double radius;
    private int damageDelay;
    private int numFlames;

    @Inject
    NapalmArrow(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Napalm Arrow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component burnDuration = getValueComponent(SkillStat.DURATION, this::getBurnDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component ignites = Translations.component("champions.skill.effect.ignites.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.napalm-arrow.description", duration, burnDuration, cooldown, ignites);
    }

    public double getBurnDuration(int level) {
        return baseBurnDuration + ((level - 1) * burnDurationIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    /**
     * @return how far the field's flames are thrown out, in blocks, before any modifier
     */
    public double getRadius(int level) {
        return radius;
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
        baseBurnDuration = getConfig("baseBurnDuration", 1.0, Double.class);
        burnDurationIncreasePerLevel = getConfig("burnDurationIncreasePerLevel", 0.5, Double.class);
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        baseDuration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        velocityMultiplier = getConfig("velocityMultiplier", 0.4, Double.class);
        yComponentVelocityMultiplier = getConfig("yComponentVelocityMultiplier", 1.0, Double.class);
        radius = getConfig("radius", 3.0, Double.class);
        damageDelay = getConfig("damageDelay", (int) DamageCause.DEFAULT_DELAY, Integer.class);
        numFlames = getConfig("numFlames", 75, Integer.class);
    }
}
