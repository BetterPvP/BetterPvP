package me.mykindos.betterpvp.clans.clans.insurance;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clan insurance: blocks broken in a clan's land are restored once the danger has passed.
 */
public final class ClanInsuranceFeature extends BaseFeature {

    @Inject
    ClanInsuranceFeature(InsuranceListener insuranceListener) {
        tick(insuranceListener);
    }

}
