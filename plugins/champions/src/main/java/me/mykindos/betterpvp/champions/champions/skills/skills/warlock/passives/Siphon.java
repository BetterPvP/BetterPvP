package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;


/**
 * Siphon: its config and description. What it does is {@link SiphonInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.BUFF, SkillTag.OFFENSIVE, SkillTag.HEALTH})
public class Siphon extends Skill implements PassiveSkill {

    /** How often Siphon checks the enemies around the warlock, in millis: every 5 ticks. */
    static final long SIPHON_UPDATE_DELAY = 250;

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseEnergySiphoned;
    private double energySiphonedIncreasePerLevel;
    private int speedStrength;
    private double speedDuration;
    private double elapsedTimeToProcAbility;
    private double healthGainedOnRandomSiphon;
    private double randomSiphonHealthGainChance;

    @Inject
    Siphon(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Siphon";
    }

    @Override
    public Component[] getDescription(int level) {
        Component energySiphoned = getValueComponent(this::getEnergySiphoned, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component speedRoman = Component.text(UtilFormat.getRomanNumeral(speedStrength), NamedTextColor.GREEN);
        Component speedDuration = getValueComponent(SkillStat.DURATION, this::getSpeedDuration, level);
        Component healthChance = getValueComponent(this::getRandomSiphonHealthGainChanceAsPercentage, level, 0);
        Component healthGain = getValueComponent(this::getHealthGainedOnRandomSiphon, level);
        Component elapsedTime = getValueComponent(this::getElapsedTimeToProcAbility, level);
        return Translations.componentLines("champions.skill.warlock.siphon.description", energySiphoned, radius, speedRoman, speedDuration, healthChance, healthGain, elapsedTime);
    }

    public double getRadius(int level) {
        return baseRadius + ((level - 1) * radiusIncreasePerLevel);
    }

    public double getEnergySiphoned(int level) {
        return baseEnergySiphoned + ((level - 1) * energySiphonedIncreasePerLevel);
    }

    public double getSpeedDuration(int level) {
        return speedDuration;
    }

    public double getElapsedTimeToProcAbility(int level) {
        return elapsedTimeToProcAbility;
    }

    long getRequiredSuccessfulUpdates(int level) {

        // 1000ms in a second
        double updatesPerSecond = ((double) 1000) / SIPHON_UPDATE_DELAY;

        // Elapsed time is given in seconds
        return Math.round(updatesPerSecond * getElapsedTimeToProcAbility(level));
    }

    double getRandomSiphonHealthGainChance(int level) {
        return randomSiphonHealthGainChance;
    }

    private int getRandomSiphonHealthGainChanceAsPercentage(int level) {
        return (int) Math.round(getRandomSiphonHealthGainChance(level) * 100);
    }

    double getHealthGainedOnRandomSiphon(int level) {
        return healthGainedOnRandomSiphon;
    }


    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }


    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    int getSpeedStrength() {
        return speedStrength;
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 4.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1.0, Double.class);
        baseEnergySiphoned = getConfig("baseEnergySiphoned", 1.0, Double.class);
        energySiphonedIncreasePerLevel = getConfig("energySiphonedIncreasePerLevel", 0.0, Double.class);

        speedStrength = getConfig("speedStrength", 2, Integer.class);
        speedDuration = getConfig("speedDuration", 2.5, Double.class);
        elapsedTimeToProcAbility = getConfig("elapsedTimeToProcAbility", 1.0, Double.class);

        healthGainedOnRandomSiphon = getConfig("healthGainedOnRandomSiphon", 2.0D, Double.class);
        randomSiphonHealthGainChance = getConfig("randomSiphonHealthGainChance", 0.2, Double.class);
    }
}
