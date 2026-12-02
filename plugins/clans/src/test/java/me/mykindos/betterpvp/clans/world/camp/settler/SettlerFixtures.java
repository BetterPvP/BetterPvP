package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.core.world.settler.ProfessionRegistry;
import me.mykindos.betterpvp.core.world.settler.TraitRegistry;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class SettlerFixtures {

    private SettlerFixtures() {
    }

    public static @NotNull CampProfessions campProfessions(@NotNull ProfessionRegistry registry) {
        return new CampProfessions(registry);
    }

    public static @NotNull CampTraits campTraits(@NotNull TraitRegistry registry) {
        return new CampTraits(registry);
    }

    public static @NotNull CampWideTraits campWideTraits(@NotNull SettlerConfig config) {
        return new CampWideTraits(config);
    }

}
