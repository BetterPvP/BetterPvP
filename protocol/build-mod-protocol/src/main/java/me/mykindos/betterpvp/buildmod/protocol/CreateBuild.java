package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Makes a build and goes there. */
@Value
public class CreateBuild {

    String name;
    /** The build to start as a copy of. Null for an empty one. */
    String from;
}
