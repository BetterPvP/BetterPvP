package me.mykindos.betterpvp.placement;

import java.util.OptionalLong;
import java.util.UUID;

/** Picks the first server for a player joining the network: their camp if they are in a clan, Spawn otherwise. */
public class JoinRouter {

    private final Placer placer;
    private final Memberships memberships;
    private final Arrivals arrivals;
    private final String campSite;
    private final String spawnSite;

    public JoinRouter(Placer placer, Memberships memberships, Arrivals arrivals, String campSite, String spawnSite) {
        this.placer = placer;
        this.memberships = memberships;
        this.arrivals = arrivals;
        this.campSite = campSite;
        this.spawnSite = spawnSite;
    }

    public JoinDecision join(UUID player) {
        final OptionalLong clan = memberships.clanOf(player);
        if (clan.isPresent()) {
            final PlacementDecision camp = placer.place(campSite, clan.getAsLong(), true);
            if (camp.isPlaced()) {
                return arrive(player, campSite, clan.getAsLong(), camp);
            }
        }
        return arrive(player, spawnSite, 0, placer.place(spawnSite, 0, false));
    }

    private JoinDecision arrive(UUID player, String siteId, long ownerId, PlacementDecision decision) {
        if (decision.isPlaced()) {
            arrivals.expect(player, siteId, ownerId, decision.getServer());
        }
        return new JoinDecision(siteId, decision);
    }
}
