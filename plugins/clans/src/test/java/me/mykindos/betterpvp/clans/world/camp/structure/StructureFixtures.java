package me.mykindos.betterpvp.clans.world.camp.structure;

import me.mykindos.betterpvp.clans.world.camp.CampStore;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class StructureFixtures {

    private StructureFixtures() {
    }

    public static @NotNull CampUpgrades campUpgrades(@NotNull CampStore store) {
        return new CampUpgrades(store);
    }

}
