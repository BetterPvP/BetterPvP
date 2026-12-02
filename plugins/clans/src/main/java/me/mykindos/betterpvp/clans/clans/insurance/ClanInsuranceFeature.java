package me.mykindos.betterpvp.clans.clans.insurance;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clan insurance: blocks broken in a clan's land are restored once the danger has passed.
 */
public final class ClanInsuranceFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanInsuranceFeature(InsuranceListener insuranceListener) {
        this.listeners = List.of(insuranceListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
