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

/**
 * Grasp: its config and description. What it does is {@link GraspInteraction}.
 */
@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Grasp extends Skill implements CooldownSkill {

    private double baseDistance;

    private double distanceIncreasePerLevel;

    private double baseDamage;

    private double damageIncreasePerLevel;

    private double speed;
    private double speedIncreasePerLevel;

    @Inject
    Grasp(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Grasp";
    }

    @Override
    public Component[] getDescription(int level) {
        Component distance = getValueComponent(SkillStat.RANGE, this::getDistance, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.grasp.description", distance, damage, cooldown);
    }

    public double getDistance(int level) {
        return baseDistance + ((level - 1) * distanceIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getSpeed(int level) {
        return speed + ((level - 1) * speedIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }


    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }


    @Override
    public void loadSkillConfig() {
        baseDistance = getConfig("baseDistance", 10.0, Double.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 5.0, Double.class);

        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);

        speed = getConfig("speed", 0.3, Double.class);
        speedIncreasePerLevel = getConfig("speedIncreasePerLevel", 0.0, Double.class);
    }
}
