package me.mykindos.betterpvp.core.framework.metrics;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Whether this server exposes Prometheus metrics, and on which port.
 */
@Value
public class MetricsConfig {

    boolean enabled;
    int port;

    public static MetricsConfig read(ExtendedYamlConfiguration config) {
        return new MetricsConfig(
                config.getOrSaveBoolean("core.metrics.enabled", false),
                config.getOrSaveObject("core.metrics.port", 9464, Integer.class));
    }

}
