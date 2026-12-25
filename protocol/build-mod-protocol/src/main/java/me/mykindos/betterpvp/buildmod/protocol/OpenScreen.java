package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Has the mod open one of its screens. A mod that doesn't have it stays where it is. */
@Value
public class OpenScreen {

    public static final String BUILDS = "builds";
    public static final String UPLOADS = "uploads";
    /** The structures of the build the player is in. */
    public static final String STRUCTURES = "structures";
    /** A new build that starts as the world the player is in. */
    public static final String NEW_BUILD = "new-build";

    String screen;
}
