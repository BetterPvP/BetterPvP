package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Puts an uploaded schematic on the player's clipboard. */
@Value
public class LoadUpload {

    String id;
}
