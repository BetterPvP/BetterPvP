package me.mykindos.betterpvp.core.resourcepack;


import java.util.Optional;

/**
 * Where the pack server records the releases of each channel.
 */
public interface PackReleaseStore {

    /**
     * The newest release of a channel, or empty when it has none.
     */
    Optional<PackRelease> latest(String channel);

}
