package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Someone placed or changed a datapoint in the build the player is in. */
@Value
public class DatapointChanged {

    Datapoint datapoint;
}
