package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks what a property can be, for the kinds of which only the server knows it. {@link Choices} answers. */
@Value
public class FindChoices {

    /** The id of the type it belongs to. */
    String datapointType;
    /** Its key. */
    String property;
    /** What the values have to contain. */
    String search;
}
