package me.mykindos.betterpvp.clans.world.camp.resource;

import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.settler.CampWideTraits;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class ResourceFixtures {

    private ResourceFixtures() {
    }

    public static @NotNull CampResources campResources(@NotNull CampStore store, @NotNull ResourceChests chests,
                                              @NotNull CampWideTraits campWide) {
        return new CampResources(store, chests, campWide);
    }

    public static @NotNull ResourceOverflow resourceOverflow(@NotNull CampStore store, @NotNull CampResources resources,
                                                    @NotNull CampConfig config) {
        return new ResourceOverflow(store, resources, config);
    }

}
