package me.mykindos.betterpvp.clans.world.discovery.hazard;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The knobs hazards are tuned with, in one place because they are read from the archetypes rather than from a service.
 */
@Value
public class HazardConfig {

    /**
     * How far a hazard may drift before it is taken off the sea.
     * <p>
     * Must stay comfortably above {@code HazardSpawnPolicy}'s spawn ranges. Hazards ahead are placed at a hundred
     * blocks, so a radius of a hundred would delete every one of them on the tick it was created and the sea would
     * look empty for reasons nobody could see.
     */
    double despawnRadius;

    /** How long a whirlpool keeps hold of the wheel. */
    long whirlpoolHoldMillis;

    /** Blindness on being stranded, covering the change of world on the way back. */
    long strandedBlindnessMillis;

    /** Nausea on being stranded, running on past the blindness so the return is still unsteady. */
    long strandedNauseaMillis;

    public static HazardConfig read(ExtendedYamlConfiguration config) {
        return new HazardConfig(
                config.getOrSaveObject("clans.discovery.hazard-despawn-radius", 120.0, Double.class),
                config.getOrSaveObject("clans.discovery.whirlpool-hold-millis", 2_000L, Long.class),
                config.getOrSaveObject("clans.discovery.stranded-blindness-millis", 4_000L, Long.class),
                config.getOrSaveObject("clans.discovery.stranded-nausea-millis", 8_000L, Long.class));
    }

}
