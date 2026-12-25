package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Makes a plot for a structure that doesn't exist yet, in the build the player is in, and takes the player there. */
@Value
public class CreatePlot {

    String name;
    /** One of {@link Structures#getGroups()}. */
    String group;
}
