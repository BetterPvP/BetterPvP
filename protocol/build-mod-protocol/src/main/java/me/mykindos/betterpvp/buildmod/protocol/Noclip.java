package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks to fly through blocks or to stop. The server sends it back once it is so, and when it ends by itself. */
@Value
public class Noclip {

    boolean on;
}
