package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Tells the mod that the player is in an uploaded world, or no longer is. */
@Value
public class Visit {

    /** What the upload is called. Null when the visit is over. */
    String name;
}
