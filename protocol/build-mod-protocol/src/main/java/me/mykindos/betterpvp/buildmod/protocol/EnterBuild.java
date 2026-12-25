package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** The player picked a build to go to. */
@Value
public class EnterBuild {

    String name;
}
