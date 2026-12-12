package me.mykindos.betterpvp.core.energy;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Spending and regenerating player energy.
 */
public final class EnergyFeature extends BaseFeature {

    @Inject
    EnergyFeature(EnergyHandler energyHandler) {
        listen(energyHandler);
    }
}
