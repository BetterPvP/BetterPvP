package me.mykindos.betterpvp.core.world.site;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.site.command.SiteCommand;
import me.mykindos.betterpvp.core.world.site.command.SiteLeaveCommand;

/**
 * Sites and their live instances: opening, hosting and draining them across the network, who is where, residency,
 * /site and /leave.
 */
public final class SitesFeature extends BaseFeature {

    @Inject
    SitesFeature(SiteRegistry registry, SiteInstances instances, Arrivals arrivals, LoginArrivals logins,
                 Residency residency, HostedSiteSlots hostedSlots, SiteAdvertiser advertiser,
                 SiteOccupancyListener occupancy, PresenceListener presence, SiteDrainHandoff drainHandoff,
                 UnownedSiteDrainMove unownedDrainMove, SiteCommand siteCommand, SiteLeaveCommand leaveCommand) {
        listen(instances, arrivals, logins, residency, occupancy, presence, drainHandoff, unownedDrainMove);
        tick(hostedSlots, advertiser);
        command(siteCommand, leaveCommand);
        reload(registry);
    }
}
