package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.world.site.command.SiteCommand;
import me.mykindos.betterpvp.core.world.site.command.SiteLeaveCommand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

@DisplayName("The sites feature, built")
class SitesFeatureRegistrationTest {

    @Test
    @DisplayName("listens with every site listener, ticks the slots and advertiser, and reloads the catalogue")
    void registersWhatItIsGiven() {
        final SiteRegistry registry = mock(SiteRegistry.class);
        final SiteInstances instances = mock(SiteInstances.class);
        final Arrivals arrivals = mock(Arrivals.class);
        final LoginArrivals logins = mock(LoginArrivals.class);
        final Residency residency = mock(Residency.class);
        final HostedSiteSlots slots = mock(HostedSiteSlots.class);
        final SiteAdvertiser advertiser = mock(SiteAdvertiser.class);
        final SiteOccupancyListener occupancy = mock(SiteOccupancyListener.class);
        final PresenceListener presence = mock(PresenceListener.class);
        final SiteDrainHandoff drain = mock(SiteDrainHandoff.class);
        final UnownedSiteDrainMove unowned = mock(UnownedSiteDrainMove.class);
        final SiteCommand site = mock(SiteCommand.class);
        final SiteLeaveCommand leave = mock(SiteLeaveCommand.class);

        final SitesFeature feature = new SitesFeature(registry, instances, arrivals, logins, residency, slots, advertiser,
                occupancy, presence, drain, unowned, site, leave);

        assertEquals(List.of(instances, arrivals, logins, residency, occupancy, presence, drain, unowned),
                List.copyOf(feature.listeners()));
        assertEquals(List.of(slots, advertiser), List.copyOf(feature.tickers()));
        assertEquals(List.of(site, leave), List.copyOf(feature.commands()));
        assertEquals(List.of(registry), List.copyOf(feature.reloadables()));
    }
}
