package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Shows a builder the model they are about to place, where it would stand. */
@Value
public class AimModel {

    /** A {@link Datapoint#MODEL}. Null when they aim no model any more. */
    Datapoint model;
}
