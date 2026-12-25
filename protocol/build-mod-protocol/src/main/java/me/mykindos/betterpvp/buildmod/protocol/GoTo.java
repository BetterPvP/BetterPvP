package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks to be taken to a datapoint of the build the player is in. */
@Value
public class GoTo {

    /** The id of the datapoint. */
    String id;
}
