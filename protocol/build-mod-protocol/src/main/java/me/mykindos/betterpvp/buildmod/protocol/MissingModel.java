package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** A model that is placed somewhere and that players wouldn't see. */
@Value
public class MissingModel {

    /** Game servers can't load it, since the asset store has no model with its name. */
    public static final String UNPUBLISHED = "unpublished";
    public static final String NOT_IN_PACK = "not-in-pack";

    String name;
    String reason;
}
