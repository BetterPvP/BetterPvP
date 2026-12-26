package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Shows a builder a model that isn't placed, and to them alone. */
@Value
public class AimModel {

    /** A {@link Datapoint#MODEL}. Null when they aim no model any more. */
    Datapoint model;
    /**
     * How many blocks wide and high it may be, whatever its size, for one that they only look at. It has its middle where the
     * datapoint is then. 0 for one that they are about to place there.
     */
    double room;
}
