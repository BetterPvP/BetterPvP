package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Tether Shot: its config and description. What it does is {@link TetherShotInteraction}.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class TetherShot extends Skill implements PreparedArrowSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double radius;
    private double escapeDistance;
    private double damageIncreasePerLevel;
    private double damage;
    private double slowDuration;

    private double slowDurationIncreasePerLevel;

    @Inject
    TetherShot(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Tether Shot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slowing = Translations.component("champions.skill.effect.slowing.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.tether-shot.description", radius, duration, damage, slowDuration, cooldown, slowing);
    }

    public double getDuration(int level) {
        return baseDuration + (durationIncreasePerLevel * (level - 1));
    }

    public double getRadius(int level){
        return radius;
    }

    public double getSlowDuration(int level){
        return slowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getEscapeDistance() {
        return escapeDistance;
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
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
        baseDuration = getConfig("baseDuration", 1.5, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.5, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        escapeDistance = getConfig("escapeDistance", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        damage = getConfig("damage", 5.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);
        slowDuration = getConfig("slowDuration", 4.0, Double.class);
    }
}