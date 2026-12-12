package me.mykindos.betterpvp.clans.world.camp.settler.recruit;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class RecruitFixtures {

    private RecruitFixtures() {
    }

    public static @NotNull CampCoins campCoins(@NotNull ClientManager clientManager, @NotNull Ledger ledger) {
        return new CampCoins(clientManager, ledger);
    }

}
