package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks how a model moves, to draw it in a menu. {@link ModelMotion} answers. */
@Value
public class FindModelMotion {

    String model;
    /** Null for what it does by itself. */
    String animation;
}
