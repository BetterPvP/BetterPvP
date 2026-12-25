package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Makes models of the props in a build that are nothing more, see {@link Datapoint#canBecomeModel()}. */
@Value
public class TurnIntoModels {

    /** The one prop. Null for all of them. */
    String id;
}
