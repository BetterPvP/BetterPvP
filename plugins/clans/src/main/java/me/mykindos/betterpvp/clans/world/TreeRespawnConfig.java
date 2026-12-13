package me.mykindos.betterpvp.clans.world;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Tree respawning in the wilderness, from {@code config.yml}.
 */
@Value
public class TreeRespawnConfig {

    /**
     * Master on/off switch. Set to {@code false} to disable the entire system.
     */
    boolean enabled;

    /**
     * Minimum number of log-column samples (out of 16 sampled positions) that must be present in a chunk before the
     * system considers the chunk "forested enough" and skips it. A lower value means only very barren chunks are
     * targeted.
     *
     * <p>The chunk is sampled at a 4×4 grid (16 positions total). Each position contributes +1 if any log or wood
     * block exists within 10 blocks above the surface at that x/z. Typical untouched-forest chunks score 6–12.
     */
    int minLogCount;

    /**
     * Maximum number of chunks held in the pending queue at any one time. Prevents unbounded memory growth when many
     * chunks are loaded.
     */
    int maxQueueSize;

    public static TreeRespawnConfig read(ExtendedYamlConfiguration config) {
        return new TreeRespawnConfig(
                config.getOrSaveBoolean("trees.respawn.enabled", true),
                config.getOrSaveInt("trees.respawn.min-log-count", 2),
                config.getOrSaveInt("trees.respawn.max-queue-size", 200));
    }

}
