package me.mykindos.betterpvp.clans.world.discovery.sighting;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The distances a sighting lives by, in one place because both the field and the marker read them.
 * <p>
 * They only make sense in one order: {@code arrival < rampStart < spawnMin < despawn}. A sighting placed inside the
 * arrival distance would land the crew on the tick it appeared, and one placed beyond the despawn distance would be
 * deleted on the same tick — either way the sea reads as empty for reasons nobody can see.
 * <p>
 * The builder states every distance by name, so a set of thresholds can be laid out without a server behind them.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
@Builder(access = AccessLevel.PACKAGE)
public class SightingConfig {

    /** Expected sightings per second, so roughly one every half-minute of sailing. */
    double sightingsPerSecond;

    /** Nearest a new island may appear. */
    double spawnMinDistance;

    /** Furthest a new island may appear. */
    double spawnMaxDistance;

    /** How far an island may fall astern before it is taken off the sea. */
    double despawnDistance;

    /** True distance at which the crew has arrived. */
    double arrivalDistance;

    /** True distance at which the marker starts growing. */
    double rampStartDistance;

    /**
     * How far from the ship the marker is drawn, whatever the true distance. The marker is a bearing, not a position:
     * an island six hundred blocks out would otherwise be drawn where no client would ever be sent it.
     */
    double pinDistance;

    public static SightingConfig read(ExtendedYamlConfiguration config) {
        return new SightingConfig(
                config.getOrSaveObject("clans.discovery.sighting-rate", 0.03, Double.class),
                config.getOrSaveObject("clans.discovery.sighting-spawn-min-distance", 600.0, Double.class),
                config.getOrSaveObject("clans.discovery.sighting-spawn-max-distance", 1_200.0, Double.class),
                config.getOrSaveObject("clans.discovery.sighting-despawn-distance", 1_500.0, Double.class),
                config.getOrSaveObject("clans.discovery.sighting-arrival-distance", 100.0, Double.class),
                config.getOrSaveObject("clans.discovery.sighting-ramp-start-distance", 200.0, Double.class),
                config.getOrSaveObject("clans.discovery.sighting-pin-distance", 100.0, Double.class));
    }

}
