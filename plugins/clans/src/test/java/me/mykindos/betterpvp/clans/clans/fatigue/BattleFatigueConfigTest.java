package me.mykindos.betterpvp.clans.clans.fatigue;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Battle fatigue settings read the keys the old {@code @Config} fields read, with the same defaults.
 */
class BattleFatigueConfigTest {

    private static final List<String> KEYS = List.of(
                "clans.fatigue.enabled",
                "clans.fatigue.decayPerSecond",
                "clans.fatigue.deathHistoryWindowSeconds",
                "clans.fatigue.threshold.worn",
                "clans.fatigue.threshold.weary",
                "clans.fatigue.threshold.exhausted",
                "clans.fatigue.combine.baseGain",
                "clans.fatigue.combine.synergy.activationThreshold",
                "clans.fatigue.combine.synergy.perExtraAxis",
                "clans.fatigue.combine.maxGainPerDeath",
                "clans.fatigue.homeCast.extraSecondsPerTier",
                "clans.fatigue.hold.secondsPerTier",
                "clans.fatigue.factor.frequency.windowSeconds",
                "clans.fatigue.factor.frequency.saturationDeaths",
                "clans.fatigue.factor.frequency.weight",
                "clans.fatigue.factor.locality.radius",
                "clans.fatigue.factor.locality.saturationDeaths",
                "clans.fatigue.factor.locality.weight",
                "clans.fatigue.factor.distance.homeRadiusBlocks",
                "clans.fatigue.factor.distance.weight",
                "clans.fatigue.factor.playerDeath.weight",
                "clans.fatigue.factor.repeatKiller.saturationDeaths",
                "clans.fatigue.factor.repeatKiller.weight",
                "clans.fatigue.slowness.secondsPerTier");

    @Test
    void anEmptyConfigGetsTheOldDefaultsAndEveryKeyWritten() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        final BattleFatigueConfig config = BattleFatigueConfig.read(yaml);

        assertEquals(false, config.isEnabled(), "clans.fatigue.enabled");
        assertEquals(0.8, config.getDecayPerSecond(), "clans.fatigue.decayPerSecond");
        assertEquals(60L, config.getDeathHistoryWindowSeconds(), "clans.fatigue.deathHistoryWindowSeconds");
        assertEquals(30.0, config.getThresholdWorn(), "clans.fatigue.threshold.worn");
        assertEquals(65.0, config.getThresholdWeary(), "clans.fatigue.threshold.weary");
        assertEquals(90.0, config.getThresholdExhausted(), "clans.fatigue.threshold.exhausted");
        assertEquals(10.0, config.getBaseGain(), "clans.fatigue.combine.baseGain");
        assertEquals(0.35, config.getSynergyActivationThreshold(), "clans.fatigue.combine.synergy.activationThreshold");
        assertEquals(0.55, config.getSynergyPerExtraAxis(), "clans.fatigue.combine.synergy.perExtraAxis");
        assertEquals(50.0, config.getMaxGainPerDeath(), "clans.fatigue.combine.maxGainPerDeath");
        assertEquals(8.0, config.getHomeCastExtraSecondsPerTier(), "clans.fatigue.homeCast.extraSecondsPerTier");
        assertEquals(7.0, config.getHoldSecondsPerTier(), "clans.fatigue.hold.secondsPerTier");
        assertEquals(120, config.getFrequencyWindowSeconds(), "clans.fatigue.factor.frequency.windowSeconds");
        assertEquals(4, config.getFrequencySaturationDeaths(), "clans.fatigue.factor.frequency.saturationDeaths");
        assertEquals(15.0, config.getFrequencyWeight(), "clans.fatigue.factor.frequency.weight");
        assertEquals(80.0, config.getLocalityRadius(), "clans.fatigue.factor.locality.radius");
        assertEquals(3, config.getLocalitySaturationDeaths(), "clans.fatigue.factor.locality.saturationDeaths");
        assertEquals(12.0, config.getLocalityWeight(), "clans.fatigue.factor.locality.weight");
        assertEquals(100.0, config.getDistanceHomeRadiusBlocks(), "clans.fatigue.factor.distance.homeRadiusBlocks");
        assertEquals(12.0, config.getDistanceWeight(), "clans.fatigue.factor.distance.weight");
        assertEquals(30.0, config.getPlayerDeathWeight(), "clans.fatigue.factor.playerDeath.weight");
        assertEquals(4, config.getRepeatKillerSaturationDeaths(), "clans.fatigue.factor.repeatKiller.saturationDeaths");
        assertEquals(15.0, config.getRepeatKillerWeight(), "clans.fatigue.factor.repeatKiller.weight");
        assertEquals(0.0, config.getSlownessSecondsPerTier(), "clans.fatigue.slowness.secondsPerTier");
        for (String key : KEYS) {
            assertTrue(yaml.isSet(key), key);
        }
    }

    @Test
    void everyKeyIsReadFromAFullConfig() {
        final ExtendedYamlConfiguration yaml = new ExtendedYamlConfiguration();
        yaml.set("clans.fatigue.enabled", true);
        yaml.set("clans.fatigue.decayPerSecond", 2.05);
        yaml.set("clans.fatigue.deathHistoryWindowSeconds", 67L);
        yaml.set("clans.fatigue.threshold.worn", 31.25);
        yaml.set("clans.fatigue.threshold.weary", 66.25);
        yaml.set("clans.fatigue.threshold.exhausted", 91.25);
        yaml.set("clans.fatigue.combine.baseGain", 11.25);
        yaml.set("clans.fatigue.combine.synergy.activationThreshold", 1.6);
        yaml.set("clans.fatigue.combine.synergy.perExtraAxis", 1.8);
        yaml.set("clans.fatigue.combine.maxGainPerDeath", 51.25);
        yaml.set("clans.fatigue.homeCast.extraSecondsPerTier", 9.25);
        yaml.set("clans.fatigue.hold.secondsPerTier", 8.25);
        yaml.set("clans.fatigue.factor.frequency.windowSeconds", 127);
        yaml.set("clans.fatigue.factor.frequency.saturationDeaths", 11);
        yaml.set("clans.fatigue.factor.frequency.weight", 16.25);
        yaml.set("clans.fatigue.factor.locality.radius", 81.25);
        yaml.set("clans.fatigue.factor.locality.saturationDeaths", 10);
        yaml.set("clans.fatigue.factor.locality.weight", 13.25);
        yaml.set("clans.fatigue.factor.distance.homeRadiusBlocks", 101.25);
        yaml.set("clans.fatigue.factor.distance.weight", 13.25);
        yaml.set("clans.fatigue.factor.playerDeath.weight", 31.25);
        yaml.set("clans.fatigue.factor.repeatKiller.saturationDeaths", 11);
        yaml.set("clans.fatigue.factor.repeatKiller.weight", 16.25);
        yaml.set("clans.fatigue.slowness.secondsPerTier", 1.25);
        final BattleFatigueConfig config = BattleFatigueConfig.read(yaml);

        assertEquals(true, config.isEnabled(), "clans.fatigue.enabled");
        assertEquals(2.05, config.getDecayPerSecond(), "clans.fatigue.decayPerSecond");
        assertEquals(67L, config.getDeathHistoryWindowSeconds(), "clans.fatigue.deathHistoryWindowSeconds");
        assertEquals(31.25, config.getThresholdWorn(), "clans.fatigue.threshold.worn");
        assertEquals(66.25, config.getThresholdWeary(), "clans.fatigue.threshold.weary");
        assertEquals(91.25, config.getThresholdExhausted(), "clans.fatigue.threshold.exhausted");
        assertEquals(11.25, config.getBaseGain(), "clans.fatigue.combine.baseGain");
        assertEquals(1.6, config.getSynergyActivationThreshold(), "clans.fatigue.combine.synergy.activationThreshold");
        assertEquals(1.8, config.getSynergyPerExtraAxis(), "clans.fatigue.combine.synergy.perExtraAxis");
        assertEquals(51.25, config.getMaxGainPerDeath(), "clans.fatigue.combine.maxGainPerDeath");
        assertEquals(9.25, config.getHomeCastExtraSecondsPerTier(), "clans.fatigue.homeCast.extraSecondsPerTier");
        assertEquals(8.25, config.getHoldSecondsPerTier(), "clans.fatigue.hold.secondsPerTier");
        assertEquals(127, config.getFrequencyWindowSeconds(), "clans.fatigue.factor.frequency.windowSeconds");
        assertEquals(11, config.getFrequencySaturationDeaths(), "clans.fatigue.factor.frequency.saturationDeaths");
        assertEquals(16.25, config.getFrequencyWeight(), "clans.fatigue.factor.frequency.weight");
        assertEquals(81.25, config.getLocalityRadius(), "clans.fatigue.factor.locality.radius");
        assertEquals(10, config.getLocalitySaturationDeaths(), "clans.fatigue.factor.locality.saturationDeaths");
        assertEquals(13.25, config.getLocalityWeight(), "clans.fatigue.factor.locality.weight");
        assertEquals(101.25, config.getDistanceHomeRadiusBlocks(), "clans.fatigue.factor.distance.homeRadiusBlocks");
        assertEquals(13.25, config.getDistanceWeight(), "clans.fatigue.factor.distance.weight");
        assertEquals(31.25, config.getPlayerDeathWeight(), "clans.fatigue.factor.playerDeath.weight");
        assertEquals(11, config.getRepeatKillerSaturationDeaths(), "clans.fatigue.factor.repeatKiller.saturationDeaths");
        assertEquals(16.25, config.getRepeatKillerWeight(), "clans.fatigue.factor.repeatKiller.weight");
        assertEquals(1.25, config.getSlownessSecondsPerTier(), "clans.fatigue.slowness.secondsPerTier");
    }

}
