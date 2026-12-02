package me.mykindos.betterpvp.proxy.resourcepack;

import java.util.Optional;

/**
 * Where a channel's releases are read from.
 */
public interface PackReleaseStore {

    /**
     * The newest release of a channel, or empty when it has none.
     */
    Optional<PackRelease> latest(String channel) throws Exception;

}
