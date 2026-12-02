package me.mykindos.betterpvp.core.framework.release;

import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Short values that change whenever published content, tuning or a resource pack release changes. Every call reads
 * the store and may throw when it cannot be reached.
 */
public interface ReleaseMarkers {

    @NotNull String content();

    @NotNull String tuning();

    /** The marker of each resource pack channel that has a release, keyed by channel. */
    @NotNull Map<String, String> packs();
}
