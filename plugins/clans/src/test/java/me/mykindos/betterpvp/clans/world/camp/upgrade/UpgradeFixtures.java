package me.mykindos.betterpvp.clans.world.camp.upgrade;

import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class UpgradeFixtures {

    private UpgradeFixtures() {
    }

    public static @NotNull ToolRack toolRack(@NotNull CampUpgrades upgrades) {
        return new ToolRack(upgrades);
    }

    public static @NotNull GuestQuarters guestQuarters(@NotNull CampUpgrades upgrades, @NotNull CampStore store,
                                              @NotNull CampPermissions permissions) {
        return new GuestQuarters(upgrades, store, permissions);
    }

}
