package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Takes the player to the plot of a structure in the build they are in. */
@Value
public class EnterStructure {

    String id;
}
