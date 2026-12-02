package me.mykindos.betterpvp.clans.world.discovery;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How an expedition handles, how long a landing stays contestable, and the weather, from the
 * {@code clans.discovery} section of {@code config.yml}.
 */
@Value
public class DiscoveryConfig {

    /**
     * The island template used for the open sea. Not a destination: it is allocated by the expedition service and must
     * never be offered as somewhere to visit.
     */
    String limboTemplate;
    double baseSpeed;
    double rudderInRate;
    double rudderOutRate;
    double rudderResistance;
    double maxYawRate;
    double hullResponse;
    double turnDrag;
    /** How long a landing stays contestable. */
    long contestWindowMillis;
    /** How long one wind lasts before another is rolled. */
    long windPeriodMillis;
    /** The slowest the weather will make a ship, as a multiple of its base speed. */
    double windMinFactor;
    double windMaxFactor;
    /** Share of the gap to the new wind closed each second, so the ship takes a few seconds to answer it. */
    double windEaseRate;

    public static DiscoveryConfig read(ExtendedYamlConfiguration config) {
        return new DiscoveryConfig(
                config.getOrSaveString("clans.discovery.limbo-template", "limbo"),
                config.getOrSaveObject("clans.discovery.base-speed", 2.0, Double.class),
                config.getOrSaveObject("clans.discovery.rudder-in-rate", 0.9, Double.class),
                config.getOrSaveObject("clans.discovery.rudder-out-rate", 0.12, Double.class),
                config.getOrSaveObject("clans.discovery.rudder-resistance", 0.65, Double.class),
                config.getOrSaveObject("clans.discovery.max-yaw-rate", 14.0, Double.class),
                config.getOrSaveObject("clans.discovery.hull-response", 1.6, Double.class),
                config.getOrSaveObject("clans.discovery.turn-drag", 0.35, Double.class),
                config.getOrSaveObject("clans.discovery.contest-window", 300_000L, Long.class),
                config.getOrSaveObject("clans.discovery.wind-period-millis", 45_000L, Long.class),
                config.getOrSaveObject("clans.discovery.wind-min-factor", 0.55, Double.class),
                config.getOrSaveObject("clans.discovery.wind-max-factor", 1.50, Double.class),
                config.getOrSaveObject("clans.discovery.wind-ease-rate", 0.25, Double.class));
    }

}
