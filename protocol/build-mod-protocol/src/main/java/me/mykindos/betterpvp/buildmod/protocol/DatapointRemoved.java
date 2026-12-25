package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Someone deleted a datapoint in the build the player is in. */
@Value
public class DatapointRemoved {

    String id;
}
