package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import lombok.CustomLog;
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
 * Ice Prison, on right click with an axe: an orb of ice that builds a sphere of ice where it lands, which the mage can
 * break early by sneaking and using it again. Its behaviour is {@link IcePrisonInteraction}; this class holds its
 * config and description.
 */
@CustomLog
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL, SkillTag.AREA, SkillTag.WORLD})
public class IcePrison extends Skill implements CooldownSkill {

    @Getter
    private int sphereSize;
    private double baseDuration;
    private double durationIncreasePerLevel;
    @Getter
    private double speed;
    @Getter
    private double variance;

    @Inject
    IcePrison(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Ice Prison";
    }

    @Override
    public Component[] getDescription(int level) {
        Component sphereSize = getValueComponent(SkillStat.RADIUS, this::getSphereSize, level, 0);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.mage.ice-prison.description", sphereSize, duration, cooldown);
    }

    double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
    }

    private int getSphereSize(int level) {
        return sphereSize;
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
        sphereSize = getConfig("sphereSize", 4, Integer.class);
        baseDuration = getConfig("baseDuration", 4.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.75, Double.class);
        speed = getConfig("speed", 1.5, Double.class);
        variance = getConfig("variance", 0.5, Double.class);
    }

}
