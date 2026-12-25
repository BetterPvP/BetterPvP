package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks which animations a model has. {@link ModelAnimations} answers. */
@Value
public class FindAnimations {

    String model;
}
