package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Answers {@link PutDatapoint}. */
@Value
public class DatapointAnswer {

    int request;
    /** What is wrong, in the player's language. Null when the datapoint is saved. */
    String problem;
    /** The key of the property that is wrong. Null when it is about the datapoint as a whole. */
    String property;
}
