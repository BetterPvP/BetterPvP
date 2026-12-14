package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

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
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;


@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.AREA})
/**
 * Upheaval: its config and description. What it does is {@link UpheavalInteraction}.
 */
@Getter
public class Upheaval extends Skill implements CooldownSkill {

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseDistance;
    private double distanceIncreasePerLevel;
    private double pullStrength;
    private double minRockHeight;
    private double maxRockHeight;
    private double heightRamp;
    private double rockScale;
    private int rocksPerStep;
    private double stepDistance;
    private int stepsPerTick;
    private double spread;
    private double hitRadius;
    private int lifespanTicks;
    private int sinkTicks;

    @Inject
    Upheaval(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Upheaval";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component distance = getValueComponent(this::getDistance, level, 1);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.knight.upheaval.description",
                distance, damage, cooldown);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getDistance(int level) {
        return baseDistance + ((level - 1) * distanceIncreasePerLevel);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 6.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        baseDistance = getConfig("baseDistance", 7.0, Double.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 0.5, Double.class);
        pullStrength = getConfig("pullStrength", 0.9, Double.class);
        minRockHeight = getConfig("minRockHeight", 0.5, Double.class);
        maxRockHeight = getConfig("maxRockHeight", 1.5, Double.class);
        heightRamp = getConfig("heightRamp", 2.5, Double.class);
        rockScale = getConfig("rockScale", 0.6, Double.class);
        rocksPerStep = getConfig("rocksPerStep", 2, Integer.class);
        stepDistance = getConfig("stepDistance", 0.6, Double.class);
        stepsPerTick = getConfig("stepsPerTick", 3, Integer.class);
        spread = getConfig("spread", 0.9, Double.class);
        hitRadius = getConfig("hitRadius", 1.8, Double.class);
        lifespanTicks = getConfig("lifespanTicks", 50, Integer.class);
        sinkTicks = getConfig("sinkTicks", 8, Integer.class);
    }
}
