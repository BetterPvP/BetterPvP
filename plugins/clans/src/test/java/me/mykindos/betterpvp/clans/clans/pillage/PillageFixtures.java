package me.mykindos.betterpvp.clans.clans.pillage;

import me.mykindos.betterpvp.clans.Clans;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class PillageFixtures {

    private PillageFixtures() {
    }

    public static @NotNull PillageHandler pillageHandler(@NotNull Clans clans) {
        return new PillageHandler(clans);
    }

}
