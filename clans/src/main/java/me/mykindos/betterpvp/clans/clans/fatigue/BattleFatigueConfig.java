package me.mykindos.betterpvp.clans.clans.fatigue;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Battle fatigue from {@code config.yml}: whether it is on, how it decays, the tier thresholds, how the factors combine
 * and weigh, and how long the punishments last.
 */
@Value
public class BattleFatigueConfig {

    boolean enabled;
    double decayPerSecond;
    long deathHistoryWindowSeconds;
    double thresholdWorn;
    double thresholdWeary;
    double thresholdExhausted;
    // combine() formula tunables, global to the algorithm rather than per factor
    double baseGain;
    /** A signal at or above this counts as an "active axis" for synergy. */
    double synergyActivationThreshold;
    /** Each active axis beyond the first multiplies the weighted sum by this much more. */
    double synergyPerExtraAxis;
    /** Hard cap on a single death's gain, so one death can't skip a whole tier. */
    double maxGainPerDeath;
    double homeCastExtraSecondsPerTier;
    double holdSecondsPerTier;
    int frequencyWindowSeconds;
    int frequencySaturationDeaths;
    double frequencyWeight;
    double localityRadius;
    int localitySaturationDeaths;
    double localityWeight;
    double distanceHomeRadiusBlocks;
    double distanceWeight;
    double playerDeathWeight;
    int repeatKillerSaturationDeaths;
    double repeatKillerWeight;
    double slownessSecondsPerTier;

    public static BattleFatigueConfig read(ExtendedYamlConfiguration config) {
        return new BattleFatigueConfig(
                config.getOrSaveBoolean("clans.fatigue.enabled", false),
                config.getOrSaveObject("clans.fatigue.decayPerSecond", 0.8, Double.class),
                config.getOrSaveObject("clans.fatigue.deathHistoryWindowSeconds", 60L, Long.class),
                config.getOrSaveObject("clans.fatigue.threshold.worn", 30.0, Double.class),
                config.getOrSaveObject("clans.fatigue.threshold.weary", 65.0, Double.class),
                config.getOrSaveObject("clans.fatigue.threshold.exhausted", 90.0, Double.class),
                config.getOrSaveObject("clans.fatigue.combine.baseGain", 10.0, Double.class),
                config.getOrSaveObject("clans.fatigue.combine.synergy.activationThreshold", 0.35, Double.class),
                config.getOrSaveObject("clans.fatigue.combine.synergy.perExtraAxis", 0.55, Double.class),
                config.getOrSaveObject("clans.fatigue.combine.maxGainPerDeath", 50.0, Double.class),
                config.getOrSaveObject("clans.fatigue.homeCast.extraSecondsPerTier", 8.0, Double.class),
                config.getOrSaveObject("clans.fatigue.hold.secondsPerTier", 7.0, Double.class),
                config.getOrSaveInt("clans.fatigue.factor.frequency.windowSeconds", 120),
                config.getOrSaveInt("clans.fatigue.factor.frequency.saturationDeaths", 4),
                config.getOrSaveObject("clans.fatigue.factor.frequency.weight", 15.0, Double.class),
                config.getOrSaveObject("clans.fatigue.factor.locality.radius", 80.0, Double.class),
                config.getOrSaveInt("clans.fatigue.factor.locality.saturationDeaths", 3),
                config.getOrSaveObject("clans.fatigue.factor.locality.weight", 12.0, Double.class),
                config.getOrSaveObject("clans.fatigue.factor.distance.homeRadiusBlocks", 100.0, Double.class),
                config.getOrSaveObject("clans.fatigue.factor.distance.weight", 12.0, Double.class),
                config.getOrSaveObject("clans.fatigue.factor.playerDeath.weight", 30.0, Double.class),
                config.getOrSaveInt("clans.fatigue.factor.repeatKiller.saturationDeaths", 4),
                config.getOrSaveObject("clans.fatigue.factor.repeatKiller.weight", 15.0, Double.class),
                config.getOrSaveObject("clans.fatigue.slowness.secondsPerTier", 0.0, Double.class));
    }

}
