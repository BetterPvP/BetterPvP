package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Publishes the build the player is in. */
@Value
public class PublishBuild {

    /** The one they saw, in case they are in another one by now. */
    String build;
    /** The place it goes live as. Null to only publish it. */
    String place;
}
