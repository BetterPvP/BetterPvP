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
                config.getOrSaveDouble("activity.decay.factor", 0.85),
                config.getOrSaveDouble("activity.decay.dead-cell", 0.01),
                config.getOrSaveDouble("activity.weight.presence", 1.0),
                config.getOrSaveDouble("activity.weight.combat", 1.0),
                config.getOrSaveDouble("activity.weight.kill", 5.0),
                config.getOrSaveDouble("activity.threshold.hotspot", 300.0),
                config.getOrSaveDouble("activity.threshold.active", 150.0),
                config.getOrSaveDouble("activity.threshold.quiet", 60.0),
                config.getOrSaveDouble("activity.min-damage-threshold", 5.0));
    }

}
