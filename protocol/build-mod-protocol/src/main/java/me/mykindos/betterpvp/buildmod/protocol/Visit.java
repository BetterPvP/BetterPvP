package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Tells the mod that the player is in an uploaded world, or no longer is. */
@Value
public class Visit {

    /** The upload's, for {@link CreateBuild}. Null when the visit is over. */
    String id;
    /** What the upload is called. */
    String name;
}
