package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Puts an uploaded schematic on the player's clipboard, or takes the player to an uploaded world. */
@Value
public class LoadUpload {

    String id;
}
