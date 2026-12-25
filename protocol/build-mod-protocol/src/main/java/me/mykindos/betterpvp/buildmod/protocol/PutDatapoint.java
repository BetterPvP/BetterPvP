package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Places a datapoint, or changes the one with its id. {@link DatapointAnswer} says how it went. */
@Value
public class PutDatapoint {

    /** Comes back in the answer. */
    int request;
    Datapoint datapoint;
}
