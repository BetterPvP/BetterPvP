package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class CampFixtures {

    private CampFixtures() {
    }

    public static @NotNull CampStore campStore(@NotNull SiteStorage storage) {
        return new CampStore(storage);
    }

}
