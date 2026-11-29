package me.mykindos.betterpvp.core.tracking;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How player activity is weighed, decays and is graded, from the {@code activity} section of {@code config.yml}.
 */
@Value
public class ActivityConfig {

    double decayFactor;
    double deadCellThreshold;
    double presenceWeight;
    double combatWeight;
    double killWeight;
    double hotspotThreshold;
    double activeThreshold;
    double quietThreshold;
    double minDamageThreshold;

    public static ActivityConfig read(ExtendedYamlConfiguration config) {
        return new ActivityConfig(
                config.getOrSaveObject("activity.decay.factor", 0.85, Double.class),
                config.getOrSaveObject("activity.decay.dead-cell", 0.01, Double.class),
                config.getOrSaveObject("activity.weight.presence", 1.0, Double.class),
                config.getOrSaveObject("activity.weight.combat", 1.0, Double.class),
                config.getOrSaveObject("activity.weight.kill", 5.0, Double.class),
                config.getOrSaveObject("activity.threshold.hotspot", 300.0, Double.class),
                config.getOrSaveObject("activity.threshold.active", 150.0, Double.class),
                config.getOrSaveObject("activity.threshold.quiet", 60.0, Double.class),
                config.getOrSaveObject("activity.min-damage-threshold", 5.0, Double.class));
    }

}
