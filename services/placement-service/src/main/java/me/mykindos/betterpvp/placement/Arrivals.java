package me.mykindos.betterpvp.placement;

import java.util.UUID;

/** Tells the server a player is sent to which site they are for. */
public interface Arrivals {

    void expect(UUID player, String siteId, long ownerId, String server);
}
