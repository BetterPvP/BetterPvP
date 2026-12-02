package me.mykindos.betterpvp.clans.clans.insurance;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Clan insurance: blocks broken in a clan's land are restored once the danger has passed.
 */
public final class ClanInsuranceFeature implements Feature {

    private final InsuranceListener insuranceListener;

    @Inject
    ClanInsuranceFeature(InsuranceListener insuranceListener) {
        this.insuranceListener = insuranceListener;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(insuranceListener);
    }

}
