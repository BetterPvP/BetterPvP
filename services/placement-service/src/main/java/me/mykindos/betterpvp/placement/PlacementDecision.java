package me.mykindos.betterpvp.placement;

import lombok.Value;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;

/** What Placement answered: an outcome from {@link PlacementMessages}, and the server or the reason. */
@Value
public class PlacementDecision {

    String outcome;
    String server;
    String reason;
    /** Nothing was placed yet, but a server is starting for it. */
    boolean starting;

    public static PlacementDecision of(String outcome, String server) {
        return new PlacementDecision(outcome, server, null, false);
    }

    public static PlacementDecision unavailable(String reason) {
        return new PlacementDecision(PlacementMessages.UNAVAILABLE, null, reason, false);
    }

    public static PlacementDecision starting(String role) {
        return new PlacementDecision(PlacementMessages.UNAVAILABLE, null, "a " + role + " server is starting", true);
    }

    public boolean isPlaced() {
        return server != null;
    }
}
