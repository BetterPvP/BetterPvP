package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Has the mod open one of its screens. A mod that doesn't have it stays where it is. */
@Value
public class OpenScreen {

    public static final String BUILDS = "builds";
    public static final String UPLOADS = "uploads";

    String screen;
}
