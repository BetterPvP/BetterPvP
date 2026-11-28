package me.mykindos.betterpvp.placement;

import lombok.Value;

/** Where a player who just joined the network goes: the site chosen for them and where it was placed. */
@Value
public class JoinDecision {

    String site;
    PlacementDecision placement;
}
