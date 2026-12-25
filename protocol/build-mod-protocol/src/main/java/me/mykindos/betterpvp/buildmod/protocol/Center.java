package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks to stand in the middle of the block the player is in. */
@Value
public class Center {

    /** Whether that is halfway up the block instead of at the bottom of it. */
    boolean halfway;
}
