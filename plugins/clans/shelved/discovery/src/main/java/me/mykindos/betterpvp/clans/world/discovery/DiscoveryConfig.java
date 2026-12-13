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
                config.getOrSaveDouble("clans.discovery.base-speed", 2.0),
                config.getOrSaveDouble("clans.discovery.rudder-in-rate", 0.9),
                config.getOrSaveDouble("clans.discovery.rudder-out-rate", 0.12),
                config.getOrSaveDouble("clans.discovery.rudder-resistance", 0.65),
                config.getOrSaveDouble("clans.discovery.max-yaw-rate", 14.0),
                config.getOrSaveDouble("clans.discovery.hull-response", 1.6),
                config.getOrSaveDouble("clans.discovery.turn-drag", 0.35),
                config.getOrSaveObject("clans.discovery.contest-window", 300_000L, Long.class),
                config.getOrSaveObject("clans.discovery.wind-period-millis", 45_000L, Long.class),
                config.getOrSaveDouble("clans.discovery.wind-min-factor", 0.55),
                config.getOrSaveDouble("clans.discovery.wind-max-factor", 1.50),
                config.getOrSaveDouble("clans.discovery.wind-ease-rate", 0.25));
    }

}
