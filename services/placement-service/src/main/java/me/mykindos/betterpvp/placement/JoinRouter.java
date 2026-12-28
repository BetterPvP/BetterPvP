package me.mykindos.betterpvp.placement;

import lombok.extern.java.Log;

import java.util.OptionalLong;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Picks the first server for a player joining the network: their camp if they are in a clan, Spawn otherwise. When the
 * Clans service cannot say which clan they are in, the join is unavailable, so the player is turned away to try again
 * rather than sent to Spawn when their clan's camp is where they belong.
 */
@Log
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
        final OptionalLong clan;
        try {
            clan = clanOf(player);
        } catch (MembershipUnknownException unknown) {
            log.log(Level.WARNING, "Turning away " + player + ", as their clan is not known", unknown);
            return new JoinDecision(campSite, PlacementDecision.unavailable("the player's clan could not be found out"));
        }
        if (clan.isPresent()) {
            final PlacementDecision camp = placer.place(campSite, clan.getAsLong(), true);
            if (camp.isStarting()) {
                return new JoinDecision(campSite, camp);
            }
            if (camp.isPlaced()) {
                return arrive(player, campSite, clan.getAsLong(), camp);
            }
        }
        return arrive(player, spawnSite, 0, placer.place(spawnSite, 0, false));
    }

    /** Asks twice, since one lost answer is the usual way not to get one. */
    private OptionalLong clanOf(UUID player) throws MembershipUnknownException {
        try {
            return memberships.clanOf(player);
        } catch (MembershipUnknownException first) {
            return memberships.clanOf(player);
        }
    }

    private JoinDecision arrive(UUID player, String siteId, long ownerId, PlacementDecision decision) {
        if (decision.isPlaced()) {
            arrivals.expect(player, siteId, ownerId, decision.getServer());
        }
        return new JoinDecision(siteId, decision);
    }
}
