package me.mykindos.betterpvp.core.world.site;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.world.site.command.SiteCommand;
import me.mykindos.betterpvp.core.world.site.command.SiteLeaveCommand;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Sites and their live instances: opening, hosting and draining them across the network, who is where, residency,
 * /site and /leave.
 */
public final class SitesFeature implements Feature {

    private final SiteRegistry registry;
    private final SiteInstances instances;
    private final NetworkPlacement placement;
    private final Residency residency;
    private final HostedSiteSlots hostedSlots;
    private final SiteAdvertiser advertiser;
    private final SiteOccupancyListener occupancy;
    private final PresenceListener presence;
    private final SiteDrainHandoff drainHandoff;
    private final UnownedSiteDrainMove unownedDrainMove;
    private final SiteCommand siteCommand;
    private final SiteLeaveCommand leaveCommand;

    @Inject
    SitesFeature(SiteRegistry registry, SiteInstances instances, NetworkPlacement placement, Residency residency,
                 HostedSiteSlots hostedSlots, SiteAdvertiser advertiser, SiteOccupancyListener occupancy,
                 PresenceListener presence, SiteDrainHandoff drainHandoff, UnownedSiteDrainMove unownedDrainMove,
                 SiteCommand siteCommand, SiteLeaveCommand leaveCommand) {
        this.registry = registry;
        this.instances = instances;
        this.placement = placement;
        this.residency = residency;
        this.hostedSlots = hostedSlots;
        this.advertiser = advertiser;
        this.occupancy = occupancy;
        this.presence = presence;
        this.drainHandoff = drainHandoff;
        this.unownedDrainMove = unownedDrainMove;
        this.siteCommand = siteCommand;
        this.leaveCommand = leaveCommand;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(instances, placement, residency, occupancy, presence, drainHandoff, unownedDrainMove);
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(hostedSlots, advertiser);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(siteCommand, leaveCommand);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(registry);
    }
}
